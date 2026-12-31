package swiftframe.mixin.present;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import swiftframe.bench.Frames;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "com.mojang.renderpearl.backend.opengl.GlSurface")
abstract class GlSurfaceMixin {
	@WrapOperation(method = "present", at = @At(value = "INVOKE", target = "Lorg/lwjgl/sdl/SDLVideo;SDL_GL_SwapWindow(J)Z", remap = false))
	private boolean swiftframe$swap(long window, Operation<Boolean> original) {
		if (Frames.beforeSwap()) {
			return true;
		}
		boolean shown = original.call(window);
		Frames.afterSwap();
		return shown;
	}
}
