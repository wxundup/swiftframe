package swiftframe.motion;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.opengl.GlTexture;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.OptionalInt;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MappableRingBuffer;
import net.minecraft.resources.Identifier;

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
		private final RenderPipeline pipeline;
		private final String shader, uniform;
		private final int size, spread;
		private MappableRingBuffer buffer;

		/** The uniform block is optional: pass null and 0. */
		Pass(String name, String shader, int spread, String uniform, int size, String... samplers) {
			// The game keeps compiled shaders by name, so two passes with the same one need two names.
			var b = RenderPipeline.builder().withLocation(Identifier.fromNamespaceAndPath("swiftframe", "motion/" + name))
				.withVertexShader(Identifier.fromNamespaceAndPath("swiftframe", "motion/screen")).withFragmentShader(Identifier.fromNamespaceAndPath("swiftframe", "motion/" + name))
				.withVertexFormat(DefaultVertexFormat.EMPTY, VertexFormat.Mode.TRIANGLES);
			if (uniform != null) {
				b.withUniform(uniform, UniformType.UNIFORM_BUFFER);
			}
			for (String s : samplers) {
				b.withSampler(s);
			}
			this.pipeline = b.build();
			this.shader = shader;
			this.uniform = uniform;
			this.size = size;
			this.spread = spread;
		}

		void run(Target target, Consumer<Values> values, Input... inputs) {
			// A resource reload throws compiled shaders away, and then the game would look for these in resource packs.
			var compiled = RenderSystem.getDevice().precompilePipeline(this.pipeline, (id, type) -> Shaders.source(id.getPath().endsWith("/screen") ? "screen.vsh" : this.shader + ".fsh", this.spread, Shaders.PLAIN + Shaders.depth(false, RenderSystem.getDevice().isZZeroToOne())));
			if (!compiled.isValid()) {
				throw new IllegalStateException("The graphics driver rejected the shader " + this.pipeline.getLocation());
			}
			var encoder = RenderSystem.getDevice().createCommandEncoder();
			if (this.uniform != null) {
				if (this.buffer == null) {
					this.buffer = new MappableRingBuffer(() -> "SwiftFrame " + this.uniform, GpuBuffer.USAGE_MAP_WRITE | GpuBuffer.USAGE_UNIFORM, this.size);
				}
				try (var view = encoder.mapBuffer(this.buffer.currentBuffer(), false, true)) {
					values.accept(new Values(view.data()));
				}
			}
			var nearest = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);
			try (RenderPass pass = encoder.createRenderPass(() -> "SwiftFrame motion", target.game.getColorTextureView(), OptionalInt.empty())) {
				pass.setPipeline(this.pipeline);
				if (this.uniform != null) {
					pass.setUniform(this.uniform, this.buffer.currentBuffer());
				}
				for (Input i : inputs) {
					pass.bindTexture(i.name, i.depth ? i.target.game.getDepthTextureView() : i.target.game.getColorTextureView(), nearest);
				}
				pass.draw(0, 3);
			}
			if (this.uniform != null) {
				this.buffer.rotate();
			}
		}
	}

	static Target main() {
		RenderTarget game = Minecraft.getInstance().getMainRenderTarget();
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
		return new Target(new TextureTarget("SwiftFrame " + name, width, height, depth));
	}

	/** A target the game can draw its HUD to. This version needs no depth for that. */
	static Target layer(Target old, String name, int width, int height, int number) {
		return fit(old, name, width, height, false);
	}

	static void copyColor(Target from, Target to) {
		RenderSystem.getDevice().createCommandEncoder().copyTextureToTexture(from.game.getColorTexture(), to.game.getColorTexture(), 0, 0, 0, 0, 0, to.width, to.height);
	}

	static void copyDepth(Target from, Target to) {
		to.game.copyDepthFrom(from.game);
	}

	/** Black or white. */
	static void clear(Target target, int white) {
		RenderSystem.getDevice().createCommandEncoder().clearColorTexture(target.game.getColorTexture(), -white);
	}

	/** The OpenGL name of the picture. */
	static int id(Target target) {
		return ((GlTexture) target.game.getColorTexture()).glId();
	}
}
