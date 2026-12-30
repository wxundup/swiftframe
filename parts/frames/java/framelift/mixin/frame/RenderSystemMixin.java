package framelift.mixin.frame;

import com.mojang.blaze3d.systems.RenderSystem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import framelift.frame.FrameFence;
import framelift.frame.VertexStream;

@Mixin(RenderSystem.class)
abstract class RenderSystemMixin {
	@Inject(method = "flipFrame", at = @At("TAIL"))
	private static void framelift$endFrame(CallbackInfo ci) {
		VertexStream.endFrame();
		FrameFence.endFrame();
	}
}
