package swiftframe.mixin.motion;

import com.mojang.blaze3d.systems.RenderSystem;
import swiftframe.motion.Mouse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RenderSystem.class)
abstract class RenderSystemMixin {
	@Inject(method = "pollEvents", at = @At("HEAD"))
	private static void swiftframe$before(CallbackInfo ci) {
		Mouse.beforePoll();
	}

	@Inject(method = "pollEvents", at = @At("TAIL"))
	private static void swiftframe$after(CallbackInfo ci) {
		Mouse.afterPoll();
	}
}
