package swiftframe.motion;

import com.mojang.blaze3d.pipeline.PipelineCache;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.ShaderSource;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.ShaderType;
import com.mojang.renderpearl.api.pipeline.UniformType;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.renderer.RenderPassLayouts;
import net.minecraft.resources.Identifier;

/** A shader pair from the jar, set up for the game's renderer. */
final class Pipe {
	/** Whether the game draws its HUD with depth. */
	static final boolean HUD_DEPTH = false;

	private final RenderPipeline pipeline;
	private final String shader;
	private final int spread;
	private PipelineCache cache;

	Pipe(String name, String shader, int spread, String uniform, String... samplers) {
		var layout = BindGroupLayout.builder();
		if (uniform != null) {
			layout.withUniform(uniform, UniformType.UNIFORM_BUFFER);
		}
		for (String s : samplers) {
			layout.withUniform(s, UniformType.COMBINED_IMAGE_SAMPLER);
		}
		// The game keeps compiled shaders by name, so two passes with the same one need two names.
		this.pipeline = RenderPipeline.builder().withLocation(id(name)).withVertexShader(id("screen")).withFragmentShader(id(name))
			.withPrimitiveTopology(PrimitiveTopology.TRIANGLES).withBindGroupLayout(layout.build()).withColorTargetState(ColorTargetState.DEFAULT).build();
		this.shader = shader;
		this.spread = spread;
	}

	private static Identifier id(String name) {
		return Identifier.fromNamespaceAndPath("swiftframe", "motion/" + name);
	}

	private String source(Identifier id) {
		String depth = Shaders.depth(true, RenderSystem.getDevice().getDeviceInfo().isZZeroToOne());
		return Shaders.source(id.getPath().endsWith("/screen") ? "screen.vsh" : this.shader + ".fsh", this.spread, Shaders.SPIRV + depth);
	}

	private CompiledRenderPipeline checked(CompiledRenderPipeline compiled) {
		if (compiled == null) {
			throw new IllegalStateException("The graphics driver rejected the shader " + this.pipeline.getLocation());
		}
		return compiled;
	}

	RenderPass open(GpuTextureView target) {
		if (this.cache == null) {
			// Not in the game's own cache, which only knows shaders from resource packs.
			this.cache = new PipelineCache(RenderSystem.getPipelineBuilder(), new ShaderSource() {
				@Override
				public String getShader(Identifier id, ShaderType type) {
					return Pipe.this.source(id);
				}

				@Override
				public CachedIncludeSource getInclude(Identifier id) {
					return null;
				}

				@Override
				public void close() {
				}
			});
		}
		CompiledRenderPipeline compiled = this.checked(this.cache.get(this.pipeline, RenderPassLayouts.COLOR_ONLY.subpass(0)));
		RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "SwiftFrame motion", RenderPassLayouts.COLOR_ONLY, target);
		pass.setPipeline(compiled);
		return pass;
	}
}
