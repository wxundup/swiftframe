package swiftframe.mixin.check;

import swiftframe.bench.MotionCheck;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MouseHandler.class)
abstract class MouseCheckMixin {
	@Inject(method = "isMouseGrabbed", at = @At("HEAD"), cancellable = true)
	private void swiftframe$grabbed(CallbackInfoReturnable<Boolean> cir) {
		if (MotionCheck.ACTIVE) {
			cir.setReturnValue(true);
		}
	}

	/** The game must not take the real pointer. */
	@Inject(method = {"grabMouse", "onButton", "onPress", "onScroll"}, at = @At("HEAD"), cancellable = true, require = 3)
	private void swiftframe$leave(CallbackInfo ci) {
		if (MotionCheck.ACTIVE) {
			ci.cancel();
		}
	}
}
