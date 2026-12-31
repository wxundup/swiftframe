package swiftframe.motion;

import swiftframe.SwiftFrame;
import swiftframe.motion.Passes.Input;
import swiftframe.motion.Passes.Pass;
import swiftframe.motion.Passes.Target;
import java.util.Arrays;
import java.util.concurrent.locks.LockSupport;
import net.minecraft.client.Minecraft;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Quaternionf;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL13C;
import org.lwjgl.opengl.GL20C;
import org.lwjgl.opengl.GL30C;
import org.lwjgl.opengl.GL32C;
import org.lwjgl.opengl.GL33C;
import org.lwjgl.opengl.WGL;
import org.lwjgl.opengl.WGLARBCreateContext;
import org.lwjgl.opengl.WGLEXTSwapControl;
import org.lwjgl.system.APIUtil;
import org.lwjgl.system.JNI;
import org.lwjgl.system.Platform;

/**
 * Late warp, after Kim et al., "Post-Render Warp with Late Input Sampling Improves Aiming Under High Latency
 * Conditions" (HPG 2020). While the game draws fewer frames than the monitor can show, a second thread shows the last
 * world picture again for every refresh, turned to where the newest mouse movement points. Hand and HUD stay in place.
 *
 * The thread has its own OpenGL context on the game's window and shares only textures. It makes no window, handles no
 * window messages and never touches input, so the game and other mods see no difference.
 */
public final class ExtraFrames {
	public static final boolean SUPPORTED = Platform.get() == Platform.WINDOWS;

	/** The game may be two frames ahead of the GPU, one picture is on show and one is being drawn. */
	private static final int SLOTS = 4;
	/** Nanoseconds before the next refresh in which a picture gets drawn and handed to Windows. */
	private static final long DRAWING = 3_500_000;
	private static final long FLUSH = SUPPORTED ? APIUtil.apiGetFunctionAddressOptional(APIUtil.apiCreateLibrary("dwmapi"), "DwmFlush") : 0;

	private static final class Slot {
		Target world, scene, black, white;
		int worldId, sceneId, blackId, whiteId, width, height;
		boolean plain;
		float yaw, pitch;
		final Matrix3f lens = new Matrix3f();
		long fence, number;
		boolean taken;
	}

	private static final Pass STILL = new Pass("still", "still", -1, null, 0, "World", "Scene", "HandDepth");

	/** LOCK guards the slots and is only held for moments. SHOWING is held while a picture goes out, which can wait for the monitor. */
	private static final Object LOCK = new Object(), SHOWING = new Object();
	private static final Slot[] slots = new Slot[SLOTS];
	/** Only the game's thread changes these two. */
	private static volatile boolean running;
	private static boolean broken;
	private static Slot drawing;
	private static boolean hasWorld, hasScene;
	private static long numbers, context, device, showNanos;
	private static double slowFor, fastFor;
	private static long lastCheck;
	private static Thread thread;
	private static volatile boolean closing;
	/** In a window Windows prevents tearing by itself. In full screen the picture has to wait if the player wants V-Sync. */
	private static volatile boolean vsync;

	/** Pictures the second thread put on the screen per second. */
	public static volatile double shownPerSecond;

	private ExtraFrames() {
	}

	public static boolean running() {
		return running;
	}

	/** True while the second thread, and not the game, shows pictures. */
	static boolean showing() {
		return running;
	}

	static long takeShowNanos() {
		long n = showNanos;
		showNanos = 0;
		return n;
	}

	public static String status() {
		return !SUPPORTED ? "Only on Windows" : !Game.openGl() ? "Only with OpenGL, not with Vulkan. Change the graphics API in the video settings" : broken ? "Not possible with this driver" : null;
	}

	// ---- the game's thread ----

	/** Decides who shows pictures. Switching waits a moment, so that a single slow frame does not flip it. */
	static void startFrame() {
		long now = System.nanoTime();
		double seconds = Math.min(0.1, (now - lastCheck) / 1e9);
		lastCheck = now;
		Minecraft mc = Minecraft.getInstance();
		vsync = mc.options.fullscreen().get() && mc.options.enableVsync().get();
		boolean possible = Motion.extra && status() == null && mc.level != null && !Game.minimized(mc);
		boolean slow = Motion.fps < Motion.refresh * (running ? 1.0 : 0.88);
		slowFor = slow ? slowFor + seconds : 0;
		fastFor = slow ? 0 : fastFor + seconds;
		if (running && (!possible || fastFor > 1)) {
			stop();
		} else if (!running && possible && slowFor > 0.5) {
			start();
		}
	}

	private static void start() {
		if (context == 0) {
			try {
				device = WGL.wglGetCurrentDC();
				long own = Game.context();
				context = WGLARBCreateContext.wglCreateContextAttribsARB(device, own, new int[] {
					WGLARBCreateContext.WGL_CONTEXT_MAJOR_VERSION_ARB, 3, WGLARBCreateContext.WGL_CONTEXT_MINOR_VERSION_ARB, 3, 0x9126, 1, 0});
				if (context == 0) {
					throw new IllegalStateException("The driver made no second OpenGL context");
				}
			} catch (RuntimeException | LinkageError e) {
				broken = true;
				SwiftFrame.LOG.warn("Extra frames are not possible here", e);
				return;
			}
			thread = new Thread(ExtraFrames::loop, "SwiftFrame extra frames");
			thread.setDaemon(true);
			thread.setPriority(Thread.MAX_PRIORITY);
			thread.start();
		}
		MotionBlur.forget();
		running = true;
		LockSupport.unpark(thread);
	}

	private static void stop() {
		running = false;
		// After this the second thread is not in the middle of a picture any more.
		synchronized (SHOWING) {
			for (Slot s : slots) {
				if (s != null) {
					release(s);
				}
			}
		}
		drawing = null;
		shownPerSecond = 0;
		MouseFeed.forget();
		// The second thread sets when a swap waits, and the driver keeps that setting per window, not per thread.
		Game.setVsync(Minecraft.getInstance(), Minecraft.getInstance().options.enableVsync().get());
	}

	private static void release(Slot s) {
		if (s.fence != 0) {
			GL32C.glDeleteSync(s.fence);
			s.fence = 0;
		}
		s.taken = false;
	}

	/** Before the game deletes its window. */
	public static void close() {
		if (thread != null) {
			stop();
			closing = true;
			LockSupport.unpark(thread);
			try {
				thread.join(2000);
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			}
		}
	}

	private static boolean turnable(Minecraft mc) {
		return Game.playing(mc) && mc.player != null && mc.getCameraEntity() == mc.player && mc.options.getCameraType().isFirstPerson()
			&& !mc.options.smoothCamera && !mc.player.isSleeping() && mc.mouseHandler.isMouseGrabbed();
	}

	private static Slot slot() {
		Target main = Passes.main();
		if (drawing != null) {
			return drawing;
		}
		Slot free = null;
		synchronized (LOCK) {
			for (int i = 0; i < SLOTS; i++) {
				if (slots[i] == null) {
					slots[i] = new Slot();
				}
				if (!slots[i].taken) {
					free = slots[i];
					break;
				}
			}
		}
		if (free == null) {
			return null;
		}
		if (free.width != main.width || free.height != main.height) {
			free.world = Passes.fit(free.world, "world", main.width, main.height, false);
			free.scene = Passes.fit(free.scene, "scene", main.width, main.height, false);
			free.black = Passes.layer(free.black, "HUD on black", main.width, main.height, 0);
			free.white = Passes.layer(free.white, "HUD on white", main.width, main.height, 1);
			free.worldId = Passes.id(free.world);
			free.sceneId = Passes.id(free.scene);
			free.blackId = Passes.id(free.black);
			free.whiteId = Passes.id(free.white);
			free.width = main.width;
			free.height = main.height;
		}
		return drawing = free;
	}

	static void skipWorld() {
		hasWorld = hasScene = false;
	}

	static void worldDone(float yaw, float pitch, Matrix4fc projection, Matrix4fc view) {
		hasWorld = hasScene = false;
		if (!turnable(Minecraft.getInstance())) {
			return;
		}
		Slot s = slot();
		if (s == null) {
			return;
		}
		Passes.begin();
		Passes.copyColor(Passes.main(), s.world);
		Passes.end();
		s.yaw = yaw;
		s.pitch = pitch;
		// Directions only: x, y and w of the projection, without any shift of the eye.
		s.lens.set(projection.m00(), projection.m01(), projection.m03(), projection.m10(), projection.m11(), projection.m13(), projection.m20(), projection.m21(), projection.m23());
		// Whatever else turned the camera, such as a mod that tilts it, stays as drawn.
		s.lens.mul(view.get3x3(new Matrix3f())).mul(view(s.yaw, s.pitch).transpose());
		hasWorld = true;
	}

	static void sceneDone() {
		if (!hasWorld) {
			return;
		}
		Slot s = drawing;
		Target main = Passes.main();
		Passes.begin();
		STILL.run(s.scene, null, new Input("World", s.world, false), new Input("Scene", main, false), new Input("HandDepth", main, true));
		Passes.clear(s.black, 0);
		Passes.clear(s.white, 1);
		Passes.end();
		hasScene = true;
	}

	/** Where the HUD is drawn once more, on black and on white. Null while that is not needed. */
	public static Target[] layers() {
		return running && hasScene ? new Target[] {drawing.black, drawing.white} : null;
	}

	/** The frame is complete. Returns true when the second thread will show it and the game must not. */
	public static boolean handOver() {
		if (!running) {
			return false;
		}
		Slot s = slot();
		if (s == null) {
			// Cannot happen while the wait below holds, but then the frame is only skipped.
			return true;
		}
		s.plain = !hasScene;
		if (s.plain) {
			Passes.begin();
			Passes.copyColor(Passes.main(), s.scene);
			Passes.end();
		}
		hasWorld = hasScene = false;
		long fence = GL32C.glFenceSync(GL32C.GL_SYNC_GPU_COMMANDS_COMPLETE, 0);
		GL11C.glFlush();
		synchronized (LOCK) {
			s.fence = fence;
			s.number = ++numbers;
			s.taken = true;
		}
		drawing = null;
		// Nothing else keeps the game from running ahead of the GPU now that it does not swap.
		long from = System.nanoTime();
		while (running) {
			boolean drawn;
			synchronized (LOCK) {
				int waiting = 0;
				for (Slot o : slots) {
					waiting += o != null && o.taken ? 1 : 0;
				}
				if (waiting < SLOTS) {
					break;
				}
				int state = GL32C.glClientWaitSync(s.fence, 0, 0);
				drawn = state == GL32C.GL_ALREADY_SIGNALED || state == GL32C.GL_CONDITION_SATISFIED;
			}
			LockSupport.parkNanos(200_000);
			long now = System.nanoTime();
			if (drawn) {
				// The GPU is done, so this is waiting for the monitor and says nothing about how fast the game is.
				showed(now - from);
			}
			from = now;
		}
		return true;
	}

	/** Time the game spent waiting for the monitor does not count when deciding how fast it can draw. */
	public static void showed(long nanos) {
		showNanos += nanos;
	}

	/** The view the game's camera has for these angles. */
	private static Matrix3f view(float yaw, float pitch) {
		return new Quaternionf().rotationYXZ((float) Math.PI - (float) Math.toRadians(yaw), (float) -Math.toRadians(pitch), 0).conjugate().get(new Matrix3f());
	}

	// ---- the second thread ----

	private static void loop() {
		try {
			if (!Game.makeCurrent(device, context)) {
				throw new IllegalStateException("The second OpenGL context cannot draw to the window");
			}
			GL.createCapabilities();
			new Presenter().run();
		} catch (Throwable e) {
			SwiftFrame.LOG.error("Extra frames stopped, the game shows its own frames again", e);
			broken = true;
			running = false;
		} finally {
			Game.makeCurrent(0, 0);
			Game.deleteContext(context);
		}
	}

	private static final class Presenter {
		private final int program, turn, turnNext, size, plain, blurred;
		private Slot current;
		private MouseFeed.View last;
		private static final int GAPS = 11;
		private long refreshed, counted, lastRead;
		/** Measured, because Windows may refresh at another rate than the monitor the window is on. */
		private final long[] gaps = new long[GAPS];
		private long pause;
		private int pictures;
		private int count;

		Presenter() {
			this.program = GL20C.glCreateProgram();
			for (String file : new String[] {"screen.vsh", "turn.fsh"}) {
				int shader = GL20C.glCreateShader(file.endsWith("vsh") ? GL20C.GL_VERTEX_SHADER : GL20C.GL_FRAGMENT_SHADER);
				GL20C.glShaderSource(shader, Shaders.source(file, 0, Shaders.PLAIN));
				GL20C.glCompileShader(shader);
				GL20C.glAttachShader(this.program, shader);
				if (GL20C.glGetShaderi(shader, GL20C.GL_COMPILE_STATUS) == 0) {
					throw new IllegalStateException(GL20C.glGetShaderInfoLog(shader));
				}
			}
			GL20C.glLinkProgram(this.program);
			GL20C.glUseProgram(this.program);
			GL30C.glBindVertexArray(GL30C.glGenVertexArrays());
			String[] names = {"World", "Scene", "HudOnBlack", "HudOnWhite"};
			for (int i = 0; i < names.length; i++) {
				GL20C.glUniform1i(GL20C.glGetUniformLocation(this.program, names[i]), i);
				int sampler = GL33C.glGenSamplers();
				int filter = i == 0 ? GL11C.GL_LINEAR : GL11C.GL_NEAREST;
				GL33C.glSamplerParameteri(sampler, GL11C.GL_TEXTURE_MIN_FILTER, filter);
				GL33C.glSamplerParameteri(sampler, GL11C.GL_TEXTURE_MAG_FILTER, filter);
				GL33C.glSamplerParameteri(sampler, GL11C.GL_TEXTURE_WRAP_S, 0x812F);
				GL33C.glSamplerParameteri(sampler, GL11C.GL_TEXTURE_WRAP_T, 0x812F);
				GL33C.glBindSampler(i, sampler);
			}
			this.turn = GL20C.glGetUniformLocation(this.program, "Turn");
			this.turnNext = GL20C.glGetUniformLocation(this.program, "TurnNext");
			this.size = GL20C.glGetUniformLocation(this.program, "Size");
			this.plain = GL20C.glGetUniformLocation(this.program, "Plain");
			this.blurred = GL20C.glGetUniformLocation(this.program, "Blurred");
		}

		void run() {
			while (!closing) {
				if (!running) {
					this.current = null;
					this.last = null;
					this.counted = this.pictures = 0;
					LockSupport.parkNanos(20_000_000);
					continue;
				}
				this.waitForRefresh();
				synchronized (SHOWING) {
					if (running && this.pick()) {
						this.show();
					}
				}
				if (this.current == null) {
					LockSupport.parkNanos(500_000);
				}
			}
		}

		/**
		 * Waits for Windows to put pictures on the screen, then as long as the next picture can still be in time: the later
		 * the mouse is read, the fresher it is. OpenGL is not used for waiting, because while one context waits for the
		 * monitor, NVIDIA's driver also stops the game's own calls. With that, extra frames cost a third of the real ones.
		 */
		private void waitForRefresh() {
			long start = System.nanoTime(), usual = 1_000_000_000L / Motion.refresh;
			boolean signal = FLUSH != 0 && JNI.callI(FLUSH) == 0;
			long now = System.nanoTime(), gap = now - this.refreshed;
			if (!signal || gap < 1_000_000) {
				// No signal to wait for, so keep the time.
				sleepUntil(Math.max(start, this.refreshed + usual));
				this.refreshed = System.nanoTime();
				return;
			}
			this.refreshed = now;
			// Sleeping could miss a refresh and make the monitor look slower than it is, so it is measured without.
			int n = this.pictures++ % 1000;
			if (n < GAPS) {
				this.gaps[n] = gap;
				if (n == GAPS - 1) {
					Arrays.sort(this.gaps);
					this.pause = Math.max(0, this.gaps[GAPS / 2] - DRAWING);
				}
			} else {
				sleepUntil(now + this.pause);
			}
		}

		private static void sleepUntil(long until) {
			long left;
			while ((left = until - System.nanoTime()) > 0 && running) {
				if (left > 1_000_000) {
					LockSupport.parkNanos(left - 700_000);
				} else {
					Thread.onSpinWait();
				}
			}
		}

		/** Takes the newest picture the GPU has finished. */
		private boolean pick() {
			synchronized (LOCK) {
				return this.pickLocked();
			}
		}

		private boolean pickLocked() {
			Slot best = this.current != null && this.current.taken ? this.current : null;
			for (Slot s : slots) {
				if (s != null && s.taken && s != this.current && s.fence != 0 && (best == null || s.number > best.number)) {
					int state = GL32C.glClientWaitSync(s.fence, 0, 0);
					if (state == GL32C.GL_ALREADY_SIGNALED || state == GL32C.GL_CONDITION_SATISFIED) {
						best = s;
					}
				}
			}
			for (Slot s : slots) {
				if (best != null && s != null && s.taken && s.number < best.number) {
					release(s);
				}
			}
			this.current = best;
			return best != null;
		}

		private void show() {
			Slot s = this.current;
			long read = System.nanoTime();
			MouseFeed.View to = s.plain ? null : MouseFeed.newest();
			if (to == null && !s.plain) {
				to = this.last == null ? new MouseFeed.View(s.yaw, s.pitch) : this.last;
			}
			GL11C.glViewport(0, 0, s.width, s.height);
			GL20C.glUniform1i(this.plain, s.plain ? 1 : 0);
			if (!s.plain) {
				Matrix3f from = new Matrix3f(s.lens).mul(view(s.yaw, s.pitch)), back = s.lens.invert(new Matrix3f());
				Matrix3f m = new Matrix3f(from).mul(view(to.yaw(), to.pitch()).transpose()).mul(back);
				float[] f = new float[9];
				GL20C.glUniformMatrix3fv(this.turn, false, m.get(f));
				boolean blur = Motion.blur && this.last != null;
				if (blur) {
					float part = (float) (Motion.halfBlur(Motion.refresh) * 1e9 / Math.max(1, read - this.lastRead));
					m.set(from).mul(view(to.yaw() + (to.yaw() - this.last.yaw()) * part, to.pitch() + (to.pitch() - this.last.pitch()) * part).transpose()).mul(back);
					GL20C.glUniformMatrix3fv(this.turnNext, false, m.get(f));
					GL20C.glUniform2f(this.size, s.width, s.height);
				}
				GL20C.glUniform1i(this.blurred, blur ? 1 : 0);
			}
			this.last = to;
			this.lastRead = read;
			int[] ids = {s.worldId, s.sceneId, s.blackId, s.whiteId};
			for (int i = 0; i < ids.length; i++) {
				GL13C.glActiveTexture(GL13C.GL_TEXTURE0 + i);
				GL11C.glBindTexture(GL11C.GL_TEXTURE_2D, ids[i]);
			}
			GL11C.glDrawArrays(GL11C.GL_TRIANGLES, 0, 3);
			Game.swap(device);
			long now = System.nanoTime();
			this.count++;
			if (now - this.counted > 500_000_000L) {
				// Again and again, because the game sets it too when the player changes V-Sync.
				if (GL.getCapabilitiesWGL().WGL_EXT_swap_control) {
					WGLEXTSwapControl.wglSwapIntervalEXT(vsync ? 1 : 0);
				}
				shownPerSecond = this.count * 1e9 / (now - this.counted);
				this.count = 0;
				this.counted = now;
			}
		}
	}
}
