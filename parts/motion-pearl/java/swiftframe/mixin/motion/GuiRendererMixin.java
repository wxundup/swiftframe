package swiftframe.mixin.motion;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import swiftframe.motion.ExtraFrames;
import java.util.function.Supplier;
import net.minecraft.client.gui.render.GuiRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(GuiRenderer.class)
abstract class GuiRendererMixin {
	@WrapOperation(method = "draw", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/render/GuiRenderer;executeDrawRange(Ljava/util/function/Supplier;Lcom/mojang/blaze3d/pipeline/RenderTarget;Lcom/mojang/renderpearl/api/buffers/GpuBufferSlice;II)V"))
	private void swiftframe$layers(GuiRenderer self, Supplier<String> label, RenderTarget target, GpuBufferSlice transforms, int from, int to, Operation<Void> original) {
		original.call(self, label, target, transforms, from, to);
		var layers = ExtraFrames.layers();
		if (layers != null) {
			for (var layer : layers) {
				original.call(self, label, layer.game(), transforms, from, to);
			}
		}
	}
}
