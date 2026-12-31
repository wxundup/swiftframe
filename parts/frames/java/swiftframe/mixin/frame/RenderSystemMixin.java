package swiftframe.mixin.frame;

import com.mojang.blaze3d.systems.RenderSystem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import swiftframe.frame.FrameFence;
import swiftframe.frame.VertexStream;

@Mixin(RenderSystem.class)
abstract class RenderSystemMixin {
	@Inject(method = "flipFrame", at = @At("TAIL"))
	private static void swiftframe$endFrame(CallbackInfo ci) {
		VertexStream.endFrame();
		FrameFence.endFrame();
	}
}
