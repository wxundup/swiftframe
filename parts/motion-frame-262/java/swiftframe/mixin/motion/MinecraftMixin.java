package swiftframe.mixin.motion;

import swiftframe.motion.ExtraFrames;
import swiftframe.motion.Motion;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class MinecraftMixin {
	@Inject(method = "renderFrame", at = @At("HEAD"))
	private void swiftframe$start(boolean advance, CallbackInfo ci) {
		Motion.startFrame();
	}

	@Inject(method = "close", at = @At("HEAD"))
	private void swiftframe$close(CallbackInfo ci) {
		ExtraFrames.close();
	}
}
