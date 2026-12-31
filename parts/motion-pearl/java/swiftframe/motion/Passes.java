package swiftframe.motion;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.textures.FilterMode;
import swiftframe.mixin.motion.GlTextureAccess;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MappableRingBuffer;
import org.joml.Vector4f;

/** Full-screen passes through the game's own renderer, with shaders read from the jar instead of a resource pack. */
public final class Passes {
	private Passes() {
	}

	/** A picture the passes read or write. */
	public static final class Target {
		final int width, height;
		private final RenderTarget game;

		private Target(RenderTarget game) {
			this.game = game;
			this.width = game.width;
			this.height = game.height;
		}

		public RenderTarget game() {
			return this.game;
		}
	}

	private static Target main;

	/** Around passes. The game's renderer keeps track of its state by itself. */
	static void begin() {
	}

	static void end() {
	}

	record Input(String name, Target target, boolean depth) {
	}

	static final class Pass {
		private final Pipe pipe;
		private final String uniform;
		private final int size;
		private MappableRingBuffer buffer;

		/** The uniform block is optional: pass null and 0. */
		Pass(String name, String shader, int spread, String uniform, int size, String... samplers) {
			this.pipe = new Pipe(name, shader, spread, uniform, samplers);
			this.uniform = uniform;
			this.size = size;
		}

		void run(Target target, Consumer<Values> values, Input... inputs) {
			if (this.uniform != null) {
				if (this.buffer == null) {
					this.buffer = new MappableRingBuffer(() -> "SwiftFrame " + this.uniform, GpuBuffer.USAGE_MAP_WRITE | GpuBuffer.USAGE_UNIFORM, this.size);
				}
				try (var view = this.buffer.currentBuffer().map(false, true)) {
					values.accept(new Values(view.data()));
				}
			}
			var nearest = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);
			try (RenderPass pass = this.pipe.open(target.game.getColorTextureView())) {
				if (this.uniform != null) {
					pass.setUniform(this.uniform, this.buffer.currentBuffer());
				}
				for (Input i : inputs) {
					pass.setUniform(i.name, i.depth ? i.target.game.getDepthTextureView() : i.target.game.getColorTextureView(), nearest);
				}
				pass.draw(3, 1, 0, 0);
			}
			if (this.uniform != null) {
				this.buffer.rotate();
			}
		}
	}

	static Target main() {
		RenderTarget game = Minecraft.getInstance().gameRenderer.mainRenderTarget();
		if (main == null || main.game != game || main.width != game.width || main.height != game.height) {
			main = new Target(game);
		}
		return main;
	}

	/** Returns a target of this size, replacing the old one when the size changed. */
	static Target fit(Target old, String name, int width, int height, boolean depth) {
		if (old != null && old.width == width && old.height == height) {
			return old;
		}
		if (old != null) {
			old.game.destroyBuffers();
		}
		return new Target(new TextureTarget("SwiftFrame " + name, width, height, GpuFormat.RGBA8_UNORM, depth ? GpuFormat.D32_FLOAT : null));
	}

	/** A target the game can draw its HUD to. */
	static Target layer(Target old, String name, int width, int height, int number) {
		return fit(old, name, width, height, Pipe.HUD_DEPTH);
	}

	static void copyColor(Target from, Target to) {
		RenderSystem.getDevice().createCommandEncoder().copyTextureToTexture(from.game.getColorTexture(), to.game.getColorTexture(), 0, 0, 0, 0, 0, to.width, to.height);
	}

	static void copyDepth(Target from, Target to) {
		to.game.copyDepthFrom(from.game);
	}

	/** Black or white, and nothing in the depth. */
	static void clear(Target target, int white) {
		var encoder = RenderSystem.getDevice().createCommandEncoder();
		var color = new Vector4f(white);
		if (target.game.getDepthTexture() == null) {
			encoder.clearColorTexture(target.game.getColorTexture(), color);
		} else {
			encoder.clearColorAndDepthTextures(target.game.getColorTexture(), color, target.game.getDepthTexture(), 0);
		}
	}

	/** The OpenGL name of the picture. */
	static int id(Target target) {
		return ((GlTextureAccess) target.game.getColorTexture()).swiftframe$id();
	}
}
