package swiftframe.motion;

import com.mojang.blaze3d.pipeline.RenderTarget;
import java.nio.ByteBuffer;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL12C;
import org.lwjgl.opengl.GL13C;
import org.lwjgl.opengl.GL14C;
import org.lwjgl.opengl.GL15C;
import org.lwjgl.opengl.GL20C;
import org.lwjgl.opengl.GL30C;
import org.lwjgl.opengl.GL31C;
import org.lwjgl.opengl.GL33C;
import org.lwjgl.system.MemoryUtil;

/**
 * Full-screen passes in plain OpenGL 3.3. The renderers of 1.21 to 1.21.11 differ too much from each other to go through
 * them, but all of them draw with OpenGL. Whatever is changed here is put back, so the game's own bookkeeping stays right.
 */
public final class Passes {
	/** A uniform block binding the game does not use. */
	private static final int BLOCK = 30, UNITS = 8;

	private static final String DEFINES = Shaders.PLAIN + Shaders.depth(false, false);
	private static Target main;
	private static final int[] layerDepth = new int[2];
	private static int layerWidth, layerHeight;
	private static int vertexArray, nearest;

	private Passes() {
	}

	/** A picture the passes read or write. */
	public static final class Target {
		final int width, height;
		private final int color, depth, framebuffer;
		private final boolean ownColor, ownDepth;
		private final RenderTarget game;

		private Target(int width, int height, int color, int depth, boolean ownColor, boolean ownDepth, RenderTarget game) {
			this.width = width;
			this.height = height;
			this.color = color;
			this.depth = depth;
			this.ownColor = ownColor;
			this.ownDepth = ownDepth;
			this.game = game;
			int read = GL11C.glGetInteger(GL30C.GL_READ_FRAMEBUFFER_BINDING), draw = GL11C.glGetInteger(GL30C.GL_DRAW_FRAMEBUFFER_BINDING);
			this.framebuffer = GL30C.glGenFramebuffers();
			GL30C.glBindFramebuffer(GL30C.GL_FRAMEBUFFER, this.framebuffer);
			GL30C.glFramebufferTexture2D(GL30C.GL_FRAMEBUFFER, GL30C.GL_COLOR_ATTACHMENT0, GL11C.GL_TEXTURE_2D, color, 0);
			if (depth != 0) {
				GL30C.glFramebufferTexture2D(GL30C.GL_FRAMEBUFFER, GL30C.GL_DEPTH_ATTACHMENT, GL11C.GL_TEXTURE_2D, depth, 0);
			}
			int state = GL30C.glCheckFramebufferStatus(GL30C.GL_FRAMEBUFFER);
			GL30C.glBindFramebuffer(GL30C.GL_READ_FRAMEBUFFER, read);
			GL30C.glBindFramebuffer(GL30C.GL_DRAW_FRAMEBUFFER, draw);
			if (state != GL30C.GL_FRAMEBUFFER_COMPLETE) {
				throw new IllegalStateException("Framebuffer state " + state);
			}
		}

		/** For the versions whose HUD is drawn to one of the game's own targets. */
		public RenderTarget game() {
			return this.game;
		}

		public int framebuffer() {
			return this.framebuffer;
		}

		private void free() {
			GL30C.glDeleteFramebuffers(this.framebuffer);
			if (this.game != null) {
				this.game.destroyBuffers();
			}
			if (this.ownColor) {
				GL11C.glDeleteTextures(this.color);
			}
			if (this.ownDepth) {
				GL11C.glDeleteTextures(this.depth);
			}
		}
	}

	record Input(String name, Target target, boolean depth) {
	}

	/** What the game had set, from begin() to end(). */
	private static final class State {
		private static final int[] SWITCHES = {GL11C.GL_BLEND, GL11C.GL_DEPTH_TEST, GL11C.GL_CULL_FACE, GL11C.GL_SCISSOR_TEST, GL11C.GL_STENCIL_TEST, GL11C.GL_COLOR_LOGIC_OP};
		private final boolean[] on = new boolean[SWITCHES.length];
		private final int[] textures = new int[UNITS], samplers = new int[UNITS], view = new int[4], polygon = new int[2];
		private final ByteBuffer mask = MemoryUtil.memAlloc(4);
		private int program, unit, array, read, draw, block;
		private boolean depthMask;

		void save() {
			for (int i = 0; i < SWITCHES.length; i++) {
				this.on[i] = GL11C.glIsEnabled(SWITCHES[i]);
				GL11C.glDisable(SWITCHES[i]);
			}
			this.program = GL11C.glGetInteger(GL20C.GL_CURRENT_PROGRAM);
			this.unit = GL11C.glGetInteger(GL13C.GL_ACTIVE_TEXTURE);
			this.array = GL11C.glGetInteger(GL30C.GL_VERTEX_ARRAY_BINDING);
			this.read = GL11C.glGetInteger(GL30C.GL_READ_FRAMEBUFFER_BINDING);
			this.draw = GL11C.glGetInteger(GL30C.GL_DRAW_FRAMEBUFFER_BINDING);
			this.block = GL11C.glGetInteger(GL31C.GL_UNIFORM_BUFFER_BINDING);
			this.depthMask = GL11C.glGetBoolean(GL11C.GL_DEPTH_WRITEMASK);
			GL11C.glGetBooleanv(GL11C.GL_COLOR_WRITEMASK, this.mask);
			GL11C.glGetIntegerv(GL11C.GL_VIEWPORT, this.view);
			GL11C.glGetIntegerv(GL11C.GL_POLYGON_MODE, this.polygon);
			for (int i = 0; i < UNITS; i++) {
				GL13C.glActiveTexture(GL13C.GL_TEXTURE0 + i);
				this.textures[i] = GL11C.glGetInteger(GL11C.GL_TEXTURE_BINDING_2D);
				this.samplers[i] = GL11C.glGetInteger(GL33C.GL_SAMPLER_BINDING);
			}
			GL11C.glPolygonMode(GL11C.GL_FRONT_AND_BACK, GL11C.GL_FILL);
			GL11C.glColorMask(true, true, true, true);
			GL11C.glDepthMask(true);
		}

		void restore() {
			for (int i = 0; i < UNITS; i++) {
				GL13C.glActiveTexture(GL13C.GL_TEXTURE0 + i);
				GL11C.glBindTexture(GL11C.GL_TEXTURE_2D, this.textures[i]);
				GL33C.glBindSampler(i, this.samplers[i]);
			}
			GL13C.glActiveTexture(this.unit);
			for (int i = 0; i < SWITCHES.length; i++) {
				if (this.on[i]) {
					GL11C.glEnable(SWITCHES[i]);
				}
			}
			GL20C.glUseProgram(this.program);
			GL30C.glBindVertexArray(this.array);
			GL30C.glBindFramebuffer(GL30C.GL_READ_FRAMEBUFFER, this.read);
			GL30C.glBindFramebuffer(GL30C.GL_DRAW_FRAMEBUFFER, this.draw);
			GL15C.glBindBuffer(GL31C.GL_UNIFORM_BUFFER, this.block);
			GL11C.glDepthMask(this.depthMask);
			GL11C.glColorMask(this.mask.get(0) != 0, this.mask.get(1) != 0, this.mask.get(2) != 0, this.mask.get(3) != 0);
			GL11C.glViewport(this.view[0], this.view[1], this.view[2], this.view[3]);
			GL11C.glPolygonMode(GL11C.GL_FRONT_AND_BACK, this.polygon[0]);
		}
	}

	private static final State STATE = new State();

	static void begin() {
		STATE.save();
		if (vertexArray == 0) {
			vertexArray = GL30C.glGenVertexArrays();
			nearest = GL33C.glGenSamplers();
			GL33C.glSamplerParameteri(nearest, GL11C.GL_TEXTURE_MIN_FILTER, GL11C.GL_NEAREST);
			GL33C.glSamplerParameteri(nearest, GL11C.GL_TEXTURE_MAG_FILTER, GL11C.GL_NEAREST);
			GL33C.glSamplerParameteri(nearest, GL11C.GL_TEXTURE_WRAP_S, GL12C.GL_CLAMP_TO_EDGE);
			GL33C.glSamplerParameteri(nearest, GL11C.GL_TEXTURE_WRAP_T, GL12C.GL_CLAMP_TO_EDGE);
		}
	}

	static void end() {
		STATE.restore();
	}

	/** Only between begin() and end(). */
	static final class Pass {
		private final String name, shader, uniform;
		private final String[] samplers;
		private final int spread, size;
		private int program, buffer;

		/** The uniform block is optional: pass null and 0. */
		Pass(String name, String shader, int spread, String uniform, int size, String... samplers) {
			this.name = name;
			this.shader = shader;
			this.spread = spread;
			this.uniform = uniform;
			this.size = size;
			this.samplers = samplers;
		}

		private void compile() {
			this.program = GL20C.glCreateProgram();
			for (String file : new String[] {"screen.vsh", this.shader + ".fsh"}) {
				int part = GL20C.glCreateShader(file.endsWith("vsh") ? GL20C.GL_VERTEX_SHADER : GL20C.GL_FRAGMENT_SHADER);
				GL20C.glShaderSource(part, Shaders.source(file, this.spread, DEFINES));
				GL20C.glCompileShader(part);
				if (GL20C.glGetShaderi(part, GL20C.GL_COMPILE_STATUS) == 0) {
					throw new IllegalStateException("The graphics driver rejected the shader " + file + ": " + GL20C.glGetShaderInfoLog(part));
				}
				GL20C.glAttachShader(this.program, part);
				GL20C.glDeleteShader(part);
			}
			GL20C.glLinkProgram(this.program);
			if (GL20C.glGetProgrami(this.program, GL20C.GL_LINK_STATUS) == 0) {
				throw new IllegalStateException("The graphics driver rejected the shader " + this.name + ": " + GL20C.glGetProgramInfoLog(this.program));
			}
			GL20C.glUseProgram(this.program);
			for (int i = 0; i < this.samplers.length; i++) {
				GL20C.glUniform1i(GL20C.glGetUniformLocation(this.program, this.samplers[i]), i);
			}
			if (this.uniform != null) {
				GL31C.glUniformBlockBinding(this.program, GL31C.glGetUniformBlockIndex(this.program, this.uniform), BLOCK);
				this.buffer = GL15C.glGenBuffers();
			}
		}

		void run(Target target, Consumer<Values> values, Input... inputs) {
			if (this.program == 0) {
				this.compile();
			}
			GL20C.glUseProgram(this.program);
			if (this.uniform != null) {
				ByteBuffer data = MemoryUtil.memAlloc(this.size);
				values.accept(new Values(data));
				GL15C.glBindBuffer(GL31C.GL_UNIFORM_BUFFER, this.buffer);
				GL15C.glBufferData(GL31C.GL_UNIFORM_BUFFER, data.flip(), GL15C.GL_STREAM_DRAW);
				GL30C.glBindBufferBase(GL31C.GL_UNIFORM_BUFFER, BLOCK, this.buffer);
				MemoryUtil.memFree(data);
			}
			for (int i = 0; i < inputs.length; i++) {
				GL13C.glActiveTexture(GL13C.GL_TEXTURE0 + i);
				GL11C.glBindTexture(GL11C.GL_TEXTURE_2D, inputs[i].depth ? inputs[i].target.depth : inputs[i].target.color);
				GL33C.glBindSampler(i, nearest);
			}
			GL30C.glBindVertexArray(vertexArray);
			GL30C.glBindFramebuffer(GL30C.GL_FRAMEBUFFER, target.framebuffer);
			GL11C.glViewport(0, 0, target.width, target.height);
			GL11C.glDrawArrays(GL11C.GL_TRIANGLES, 0, 3);
		}
	}

	static Target main() {
		RenderTarget game = Minecraft.getInstance().getMainRenderTarget();
		int color = Game.color(game), depth = Game.depth(game);
		if (main == null || main.color != color || main.depth != depth || main.width != game.width || main.height != game.height) {
			if (main != null) {
				GL30C.glDeleteFramebuffers(main.framebuffer);
			}
			main = new Target(game.width, game.height, color, depth, false, false, null);
		}
		return main;
	}

	private static int texture(int width, int height, boolean depth) {
		int was = GL11C.glGetInteger(GL11C.GL_TEXTURE_BINDING_2D);
		int format = GL11C.GL_RGBA8;
		if (depth) {
			// Depth can only be copied between equal formats, and the game or another mod may have chosen any.
			GL11C.glBindTexture(GL11C.GL_TEXTURE_2D, main().depth);
			format = GL11C.glGetTexLevelParameteri(GL11C.GL_TEXTURE_2D, 0, GL11C.GL_TEXTURE_INTERNAL_FORMAT);
		}
		int id = GL11C.glGenTextures();
		GL11C.glBindTexture(GL11C.GL_TEXTURE_2D, id);
		GL11C.glTexParameteri(GL11C.GL_TEXTURE_2D, GL12C.GL_TEXTURE_MAX_LEVEL, 0);
		GL11C.glTexParameteri(GL11C.GL_TEXTURE_2D, GL11C.GL_TEXTURE_MIN_FILTER, GL11C.GL_NEAREST);
		GL11C.glTexParameteri(GL11C.GL_TEXTURE_2D, GL11C.GL_TEXTURE_MAG_FILTER, GL11C.GL_NEAREST);
		if (depth) {
			GL11C.glTexParameteri(GL11C.GL_TEXTURE_2D, GL14C.GL_TEXTURE_COMPARE_MODE, GL11C.GL_NONE);
		}
		GL11C.glTexImage2D(GL11C.GL_TEXTURE_2D, 0, format, width, height, 0, depth ? GL11C.GL_DEPTH_COMPONENT : GL11C.GL_RGBA, depth ? GL11C.GL_FLOAT : GL11C.GL_UNSIGNED_BYTE, (ByteBuffer) null);
		GL11C.glBindTexture(GL11C.GL_TEXTURE_2D, was);
		return id;
	}

	/** Returns a target of this size, replacing the old one when the size changed. */
	static Target fit(Target old, String name, int width, int height, boolean depth) {
		if (old != null && old.width == width && old.height == height) {
			return old;
		}
		if (old != null) {
			old.free();
		}
		return new Target(width, height, texture(width, height, false), depth ? texture(width, height, true) : 0, true, depth, null);
	}

	/** A target the game can draw its HUD to. Where the HUD needs a depth buffer, those with the same number share one. */
	static Target layer(Target old, String name, int width, int height, int number) {
		if (old != null) {
			old.free();
		}
		RenderTarget game = Game.layer("SwiftFrame " + name, width, height);
		if (game != null) {
			return new Target(width, height, Game.color(game), 0, false, false, game);
		}
		if (layerWidth != width || layerHeight != height) {
			for (int i = 0; i < layerDepth.length; i++) {
				GL11C.glDeleteTextures(layerDepth[i]);
				layerDepth[i] = texture(width, height, true);
			}
			layerWidth = width;
			layerHeight = height;
		}
		return new Target(width, height, texture(width, height, false), layerDepth[number], true, false, null);
	}

	private static void copy(Target from, Target to, int what) {
		GL30C.glBindFramebuffer(GL30C.GL_READ_FRAMEBUFFER, from.framebuffer);
		GL30C.glBindFramebuffer(GL30C.GL_DRAW_FRAMEBUFFER, to.framebuffer);
		GL30C.glBlitFramebuffer(0, 0, from.width, from.height, 0, 0, to.width, to.height, what, GL11C.GL_NEAREST);
	}

	static void copyColor(Target from, Target to) {
		copy(from, to, GL11C.GL_COLOR_BUFFER_BIT);
	}

	static void copyDepth(Target from, Target to) {
		copy(from, to, GL11C.GL_DEPTH_BUFFER_BIT);
	}

	/** Black or white, and nothing in the depth buffer. */
	static void clear(Target target, int white) {
		GL30C.glBindFramebuffer(GL30C.GL_FRAMEBUFFER, target.framebuffer);
		GL30C.glClearBufferfv(GL11C.GL_COLOR, 0, new float[] {white, white, white, white});
		if (target.depth != 0) {
			GL30C.glClearBufferfv(GL11C.GL_DEPTH, 0, new float[] {1});
		}
	}

	/** The OpenGL name of the picture. */
	static int id(Target target) {
		return target.color;
	}

	/** Whether the game is drawing to the main picture right now. */
	private static boolean onMain(int attachment, int texture) {
		return GL30C.glGetFramebufferAttachmentParameteri(GL30C.GL_DRAW_FRAMEBUFFER, attachment, GL30C.GL_FRAMEBUFFER_ATTACHMENT_OBJECT_TYPE) == GL11C.GL_TEXTURE
			&& GL30C.glGetFramebufferAttachmentParameteri(GL30C.GL_DRAW_FRAMEBUFFER, attachment, GL30C.GL_FRAMEBUFFER_ATTACHMENT_OBJECT_NAME) == texture;
	}

	/** For the versions that draw the HUD piece by piece: whatever was just drawn to the main picture goes to the layers too. */
	public static void repeat(Runnable draw, boolean clearsDepth) {
		Target[] layers = ExtraFrames.layers();
		if (layers == null) {
			return;
		}
		int bound = GL11C.glGetInteger(GL30C.GL_DRAW_FRAMEBUFFER_BINDING);
		if (bound == 0 || !(clearsDepth ? onMain(GL30C.GL_DEPTH_ATTACHMENT, main().depth) : onMain(GL30C.GL_COLOR_ATTACHMENT0, main().color))) {
			return;
		}
		for (Target t : layers) {
			GL30C.glBindFramebuffer(GL30C.GL_DRAW_FRAMEBUFFER, t.framebuffer);
			draw.run();
		}
		GL30C.glBindFramebuffer(GL30C.GL_DRAW_FRAMEBUFFER, bound);
	}
}
