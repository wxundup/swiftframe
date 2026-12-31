package swiftframe.mixin.check;

import com.mojang.blaze3d.platform.SDLEventHandler;
import swiftframe.bench.MotionCheck;
import swiftframe.bench.Rig;
import org.lwjgl.sdl.SDL_Event;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SDLEventHandler.class)
abstract class SdlCheckMixin {
	@Inject(method = "handleMouseMotionEvent", at = @At("HEAD"), cancellable = true)
	private void swiftframe$only(SDL_Event event, CallbackInfo ci) {
		if (MotionCheck.ACTIVE && event.motion().which() != Rig.FAKE) {
			ci.cancel();
		}
	}
}
