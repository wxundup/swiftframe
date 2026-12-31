package swiftframe.mixin.check;

import swiftframe.bench.MotionCheck;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
abstract class MinecraftCheckMixin {
	@Inject(method = "runTick", at = @At("TAIL"))
	private void swiftframe$check(boolean advance, CallbackInfo ci) {
		if (MotionCheck.ACTIVE) {
			MotionCheck.frame();
		}
	}

	/** The test window stays in the background, but the simulated mouse has to count. */
	@Inject(method = "isWindowActive", at = @At("HEAD"), cancellable = true)
	private void swiftframe$active(CallbackInfoReturnable<Boolean> cir) {
		if (MotionCheck.ACTIVE) {
			cir.setReturnValue(true);
		}
	}
}
