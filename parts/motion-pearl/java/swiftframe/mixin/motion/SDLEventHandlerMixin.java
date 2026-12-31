package swiftframe.mixin.motion;

import com.mojang.blaze3d.platform.SDLEventHandler;
import swiftframe.motion.Mouse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SDLEventHandler.class)
abstract class SDLEventHandlerMixin {
	@Inject(method = "pollEvents", at = @At("TAIL"))
	private void swiftframe$polled(CallbackInfo ci) {
		Mouse.polled();
	}
}
