package swiftframe.motion;

import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.pipeline.BindGroupLayout;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTextureView;
import java.util.Optional;
import net.minecraft.resources.Identifier;

/** A shader pair from the jar, set up for the game's renderer. */
final class Pipe {
	/** Whether the game draws its HUD with depth. */
	static final boolean HUD_DEPTH = true;

	private final RenderPipeline pipeline;
	private final String shader;
	private final int spread;

	Pipe(String name, String shader, int spread, String uniform, String... samplers) {
		var layout = BindGroupLayout.builder();
		if (uniform != null) {
			layout.withUniform(uniform, UniformType.UNIFORM_BUFFER);
		}
		for (String s : samplers) {
			layout.withSampler(s);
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
		return Shaders.source(id.getPath().endsWith("/screen") ? "screen.vsh" : this.shader + ".fsh", this.spread, Shaders.PLAIN + depth);
	}

	RenderPass open(GpuTextureView target) {
		// A resource reload throws compiled shaders away, and then the game would look for these in resource packs.
		if (!RenderSystem.getDevice().precompilePipeline(this.pipeline, (id, type) -> this.source(id)).isValid()) {
			throw new IllegalStateException("The graphics driver rejected the shader " + this.pipeline.getLocation());
		}
		RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "SwiftFrame motion", target, Optional.empty());
		pass.setPipeline(this.pipeline);
		return pass;
	}
}
