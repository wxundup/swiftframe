package swiftframe.mixin.motion;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.mojang.blaze3d.pipeline.RenderTarget;
import swiftframe.motion.ExtraFrames;
import swiftframe.motion.Motion;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class MinecraftMixin {
	@Inject(method = "runTick", at = @At("HEAD"))
	private void swiftframe$start(boolean advance, CallbackInfo ci) {
		Motion.startFrame();
	}

	@WrapWithCondition(method = "runTick", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/pipeline/RenderTarget;blitToScreen(II)V"))
	private boolean swiftframe$handOver(RenderTarget main, int width, int height) {
		return !ExtraFrames.handOver();
	}

	@Inject(method = "close", at = @At("HEAD"))
	private void swiftframe$close(CallbackInfo ci) {
		ExtraFrames.close();
	}
}
