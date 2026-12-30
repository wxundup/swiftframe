package framelift.present;

import framelift.Framelift;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import org.lwjgl.PointerBuffer;
import org.lwjgl.opengl.EXTMemoryObject;
import org.lwjgl.opengl.EXTMemoryObjectWin32;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL30C;
import org.lwjgl.opengl.GL32C;
import org.lwjgl.opengl.GL45C;
import org.lwjgl.opengl.GLCapabilities;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.system.Platform;

/**
 * Shows finished OpenGL frames through a DXGI flip-model swapchain, the way Direct3D games do, because SwapBuffers
 * goes through a much slower copy path on Windows. The picture is copied once into a texture shared with Direct3D 11.
 * A second thread waits until the GPU has finished that copy and hands the frame to Windows. Every frame that is
 * counted is presented: when the second thread falls behind, the render thread waits.
 *
 * GL_EXT_semaphore would let the GPU do the waiting, but signalling one stalls the render thread for as long as the
 * GPU still has work (about 0.3 ms per frame on an RTX 5070 Ti), so the second thread has its own OpenGL context.
 *
 * Any failure turns this off for the session and the game goes back to SwapBuffers. Nothing in here touches OpenGL
 * state that the game keeps track of.
 */
public final class FlipPresenter {
	private static final int SLOTS = 3;
	/** Windows holds on to a few. With 3 the presenter thread waits for one, from 6 on more does not help. */
	private static final int BUFFERS = 6;
	private static final int RGBA8 = 28;
	private static final int ALLOW_TEARING = 0x800;
	private static final int PRESENT_TEARING = 0x200;

	private static Boolean supported;
	private static FlipPresenter current;
	private static boolean captured, announced;
	private static volatile boolean vsync;

	private final int width, height;
	private long child, factory, adapter, device, device5, context, swapchain, backBuffer;
	/** Counts the frames Direct3D has finished reading. */
	private long fence;
	private final long[] textures = new long[SLOTS], handles = new long[SLOTS], syncs = new long[SLOTS];
	private final int[] memory = new int[SLOTS], glTextures = new int[SLOTS], fbos = new int[SLOTS];
	/** The game window's device context and a second OpenGL context for the presenter thread. */
	private long dc, helper;
	private Com.Fn present, signal, copy, completed, showWindow, makeCurrent;
	private final ArrayBlockingQueue<Long> queue = new ArrayBlockingQueue<>(SLOTS + 1);
	private final Semaphore free = new Semaphore(SLOTS - 1);
	private Thread thread;
	private volatile Throwable failure;
	private long frame;
	private boolean shown = true;

	private FlipPresenter(int width, int height) {
		this.width = width;
		this.height = height;
	}

	private static boolean usable() {
		if (supported == null) {
			GLCapabilities c = GL.getCapabilities();
			// The game asks for OpenGL 3.3, so newer features have to be looked up as extensions.
			supported = Platform.get() == Platform.WINDOWS && Platform.getArchitecture() == Platform.Architecture.X64 && c.OpenGL32 && (c.OpenGL45 || c.GL_ARB_direct_state_access) && c.GL_EXT_memory_object && c.GL_EXT_memory_object_win32;
			Framelift.LOG.info("Fast frame presentation {}", supported ? "is available" : "is not supported here, using the game's own");
		}
		return supported;
	}

	/** Copies the finished picture. Returns false when the game should present the normal way. */
	public static boolean capture(int framebuffer, int width, int height) {
		if (width <= 0 || height <= 0 || !usable()) {
			return false;
		}
		try {
			if (current != null && (current.width != width || current.height != height)) {
				close();
			}
			if (current == null) {
				current = new FlipPresenter(width, height);
				current.open();
			}
			if (!current.shown) {
				current.show(true);
			}
			current.copy(framebuffer);
			captured = true;
			return true;
		} catch (Throwable t) {
			Framelift.LOG.warn("Fast frame presentation failed, going back to the game's own", t);
			supported = false;
			close();
			// The game checks for errors after its own calls and would blame itself for ours.
			for (int i = 0; i < 16 && GL11C.glGetError() != 0; i++) {
			}
			return false;
		}
	}

	/** Hands the captured picture over. Returns false when nothing was captured. */
	public static boolean submit(boolean sync) {
		if (!captured) {
			// The game drew this frame to its own window, so the last one from here must not cover it.
			hide();
			return false;
		}
		captured = false;
		vsync = sync;
		current.queue.add(current.frame);
		return true;
	}

	/** The switch was turned off: uncover the game's own window, but keep everything ready. */
	public static void hide() {
		if (current != null && current.shown) {
			current.show(false);
		}
	}

	private void show(boolean on) {
		this.showWindow.call(this.child, on ? 8 : 0);
		this.shown = on;
	}

	private void open() {
		try (MemoryStack stack = MemoryStack.stackPush()) {
			PointerBuffer out = stack.callocPointer(1);
			this.dc = Com.function("opengl32", "wglGetCurrentDC", "p").call();
			long gl = Com.function("opengl32", "wglGetCurrentContext", "p").call();
			long parent = Com.function("user32", "WindowFromDC", "pp").call(this.dc);
			if (parent == 0 || gl == 0) {
				throw new IllegalStateException("No OpenGL window");
			}
			// The driver owns the game's window, so the picture goes into a child that covers it. The child is
			// disabled, which makes Windows send all mouse input to the game's window as before.
			this.child = Com.function("user32", "CreateWindowExW", "pippiiiiipppp").call(4, MemoryUtil.memAddress(stack.UTF16("STATIC")), 0, 0x58000000, 0, 0, this.width, this.height, parent, 0, 0, 0);
			if (this.child == 0) {
				throw new IllegalStateException("No child window");
			}
			this.showWindow = Com.function("user32", "ShowWindow", "ipi");
			Com.check("CreateDXGIFactory2", Com.function("dxgi", "CreateDXGIFactory2", "iipp").call(0, Com.guid(stack, "50c83a1c-e072-4c48-87b0-3630fa36a6d0"), out.address()));
			this.factory = out.get(0);
			this.adapter = this.findAdapter(stack, out);
			PointerBuffer base = stack.callocPointer(1);
			Com.check("D3D11CreateDevice", Com.function("d3d11", "D3D11CreateDevice", "ipipipiippp").call(this.adapter, 0, 0, 0, 0, 0, 7, out.address(), 0, base.address()));
			this.device = out.get(0);
			try {
				this.device5 = Com.query(stack, this.device, "8ffde202-a0e7-45df-9e01-e837801b5ea0");
				this.context = Com.query(stack, base.get(0), "917600da-f58c-4c33-98d8-3e15b390fa24");
			} finally {
				Com.release(base.get(0));
			}

			// Flip and discard, opaque, tearing allowed for uncapped frame rates.
			IntBuffer desc = stack.ints(this.width, this.height, RGBA8, 0, 1, 0, 0x20, BUFFERS, 0, 4, 3, ALLOW_TEARING);
			Com.check("CreateSwapChainForHwnd", Com.method(this.factory, 15, "ippppppp").call(this.factory, this.device, this.child, MemoryUtil.memAddress(desc), 0, 0, out.address()));
			this.swapchain = out.get(0);
			Com.check("MakeWindowAssociation", Com.method(this.factory, 8, "ippi").call(this.factory, parent, 3));
			Com.check("GetBuffer", Com.method(this.swapchain, 9, "ipipp").call(this.swapchain, 0, Com.guid(stack, "6f15aaf2-d208-4e89-9ab4-489535d34f9c"), out.address()));
			this.backBuffer = out.get(0);
			for (int i = 0; i < SLOTS; i++) {
				this.share(stack, out, i);
			}
			Com.check("CreateFence", Com.method(this.device5, 68, "ippipp").call(this.device5, 0, 0, Com.guid(stack, "affde9d1-1df7-4bb7-8a34-0f46251dab80"), out.address()));
			this.fence = out.get(0);

			long create = Com.function("opengl32", "wglGetProcAddress", "pp").call(MemoryUtil.memAddress(stack.ASCII("wglCreateContextAttribsARB")));
			// OpenGL 3.3 core like the game's own context, which it shares objects with.
			this.helper = new Com.Fn(create, "pppp").call(this.dc, gl, MemoryUtil.memAddress(stack.ints(0x2091, 3, 0x2092, 3, 0x9126, 1, 0)));
			if (this.helper == 0) {
				throw new IllegalStateException("No second OpenGL context");
			}
		}
		int error = GL11C.glGetError();
		if (error != 0) {
			throw new IllegalStateException("OpenGL error " + error + " while sharing with Direct3D");
		}
		this.makeCurrent = Com.function("opengl32", "wglMakeCurrent", "ipp");
		this.present = Com.method(this.swapchain, 8, "ipii");
		this.signal = Com.method(this.context, 147, "ippp");
		this.copy = Com.method(this.context, 47, "vppp");
		this.completed = Com.method(this.fence, 8, "pp");
		this.thread = new Thread(this::run, "Framelift presenter");
		this.thread.setDaemon(true);
		this.thread.setPriority(Thread.MAX_PRIORITY);
		this.thread.start();
		if (!announced) {
			announced = true;
			Framelift.LOG.info("Presenting {}x{} through a flip-model swapchain", this.width, this.height);
		}
	}

	/** Laptops have two GPUs, so ask for the one that OpenGL is running on. */
	private long findAdapter(MemoryStack stack, PointerBuffer out) {
		ByteBuffer id = stack.malloc(8);
		EXTMemoryObject.glGetUnsignedBytevEXT(EXTMemoryObjectWin32.GL_DEVICE_LUID_EXT, id);
		long luid = id.getLong(0);
		long desc = stack.nmalloc(8, 304);
		Com.Fn enumerate = Com.method(this.factory, 7, "ipip");
		for (int i = 0; enumerate.call(this.factory, i, out.address()) >= 0; i++) {
			long candidate = out.get(0);
			if (Com.method(candidate, 8, "ipp").call(candidate, desc) >= 0 && MemoryUtil.memGetLong(desc + 296) == luid) {
				return candidate;
			}
			Com.release(candidate);
		}
		throw new IllegalStateException("The OpenGL GPU was not found by Direct3D");
	}

	private void share(MemoryStack stack, PointerBuffer out, int i) {
		IntBuffer desc = stack.ints(this.width, this.height, 1, 1, RGBA8, 1, 0, 0, 0x28, 0, 0x802);
		Com.check("CreateTexture2D", Com.method(this.device, 5, "ipppp").call(this.device, MemoryUtil.memAddress(desc), 0, out.address()));
		this.textures[i] = out.get(0);
		long resource = Com.query(stack, this.textures[i], "30961379-4609-4a41-998e-54fe567ee0c1");
		long shared = Com.method(resource, 13, "ippipp").call(resource, 0, 0x80000001, 0, out.address());
		Com.release(resource);
		Com.check("CreateSharedHandle", shared);
		// The driver may open the handle late, so it stays open as long as the presenter.
		this.handles[i] = out.get(0);
		this.memory[i] = EXTMemoryObject.glCreateMemoryObjectsEXT();
		EXTMemoryObject.glMemoryObjectParameteriEXT(this.memory[i], EXTMemoryObject.GL_DEDICATED_MEMORY_OBJECT_EXT, 1);
		EXTMemoryObjectWin32.glImportMemoryWin32HandleEXT(this.memory[i], (long) this.width * this.height * 8, EXTMemoryObjectWin32.GL_HANDLE_TYPE_D3D11_IMAGE_EXT, this.handles[i]);
		this.glTextures[i] = GL45C.glCreateTextures(GL11C.GL_TEXTURE_2D);
		EXTMemoryObject.glTextureStorageMem2DEXT(this.glTextures[i], 1, GL11C.GL_RGBA8, this.width, this.height, this.memory[i], 0);
		this.fbos[i] = GL45C.glCreateFramebuffers();
		GL45C.glNamedFramebufferTexture(this.fbos[i], GL30C.GL_COLOR_ATTACHMENT0, this.glTextures[i], 0);
		int status = GL45C.glCheckNamedFramebufferStatus(this.fbos[i], GL30C.GL_FRAMEBUFFER);
		if (status != GL30C.GL_FRAMEBUFFER_COMPLETE) {
			throw new IllegalStateException("Shared framebuffer is incomplete: " + status);
		}
	}

	private void copy(int framebuffer) throws Throwable {
		if (!this.free.tryAcquire(3, TimeUnit.SECONDS)) {
			throw new IllegalStateException("The presenter thread stopped answering");
		}
		if (this.failure != null) {
			throw this.failure;
		}
		long f = ++this.frame;
		int slot = (int) (f % SLOTS);
		long start = System.nanoTime();
		while (this.completed.call(this.fence) < f - SLOTS) {
			if (System.nanoTime() - start > 3_000_000_000L) {
				throw new IllegalStateException("Direct3D stopped answering");
			}
			Thread.onSpinWait();
		}
		// Direct3D counts rows from the top, OpenGL from the bottom.
		GL45C.glBlitNamedFramebuffer(framebuffer, this.fbos[slot], 0, 0, this.width, this.height, 0, this.height, this.width, 0, GL11C.GL_COLOR_BUFFER_BIT, GL11C.GL_NEAREST);
		this.syncs[slot] = GL32C.glFenceSync(GL32C.GL_SYNC_GPU_COMMANDS_COMPLETE, 0);
		GL11C.glFlush();
	}

	private void run() {
		try {
			if (this.makeCurrent.call(this.dc, this.helper) == 0) {
				throw new IllegalStateException("The second OpenGL context cannot be used");
			}
			GL.createCapabilities();
			while (true) {
				long f = this.queue.take();
				if (f < 0) {
					return;
				}
				int slot = (int) (f % SLOTS);
				int result = GL32C.glClientWaitSync(this.syncs[slot], 0, 3_000_000_000L);
				if (result == GL32C.GL_TIMEOUT_EXPIRED || result == GL32C.GL_WAIT_FAILED) {
					throw new IllegalStateException("The GPU did not finish a frame");
				}
				GL32C.glDeleteSync(this.syncs[slot]);
				this.syncs[slot] = 0;
				this.copy.call(this.context, this.backBuffer, this.textures[slot]);
				Com.check("Signal", this.signal.call(this.context, this.fence, f));
				boolean sync = vsync;
				Com.check("Present", this.present.call(this.swapchain, sync ? 1 : 0, sync ? 0 : PRESENT_TEARING));
				this.free.release();
			}
		} catch (Throwable t) {
			this.failure = t;
			this.free.release(SLOTS);
		} finally {
			this.makeCurrent.call(0, 0);
			GL.setCapabilities(null);
		}
	}

	public static void close() {
		FlipPresenter p = current;
		if (p == null) {
			return;
		}
		current = null;
		captured = false;
		try {
			if (p.thread != null) {
				p.queue.offer(-1L);
				p.thread.join(5000);
				if (p.thread.isAlive()) {
					// It may still be inside the driver, and freeing what it uses would crash the game.
					Framelift.LOG.warn("The presenter thread does not stop, so its resources stay allocated");
					supported = false;
					p.show(false);
					return;
				}
			}
			GL11C.glFinish();
			for (int i = 0; i < SLOTS; i++) {
				if (p.syncs[i] != 0) {
					GL32C.glDeleteSync(p.syncs[i]);
				}
				if (p.fbos[i] != 0) {
					GL30C.glDeleteFramebuffers(p.fbos[i]);
				}
				if (p.glTextures[i] != 0) {
					GL11C.glDeleteTextures(p.glTextures[i]);
				}
				if (p.memory[i] != 0) {
					EXTMemoryObject.glDeleteMemoryObjectsEXT(p.memory[i]);
				}
				Com.release(p.textures[i]);
				if (p.handles[i] != 0) {
					Com.function("kernel32", "CloseHandle", "ip").call(p.handles[i]);
				}
			}
			for (long o : new long[] {p.fence, p.backBuffer, p.swapchain, p.context, p.device5, p.device, p.adapter, p.factory}) {
				Com.release(o);
			}
			if (p.child != 0) {
				Com.function("user32", "DestroyWindow", "ip").call(p.child);
			}
			if (p.helper != 0) {
				Com.function("opengl32", "wglDeleteContext", "ip").call(p.helper);
			}
		} catch (Throwable t) {
			Framelift.LOG.warn("Could not clean up frame presentation", t);
			supported = false;
		}
	}
}
