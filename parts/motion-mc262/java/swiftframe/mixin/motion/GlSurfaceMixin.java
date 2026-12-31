package swiftframe.mixin.motion;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import swiftframe.motion.ExtraFrames;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "com.mojang.blaze3d.opengl.GlSurface")
abstract class GlSurfaceMixin {
	/** The second thread draws to the window now, so the finished picture goes to it instead. */
	@Inject(method = "blitFromTexture", at = @At("HEAD"), cancellable = true)
	private void swiftframe$handOver(CallbackInfo ci) {
		if (ExtraFrames.handOver()) {
			ci.cancel();
		}
	}

	@WrapOperation(method = "present", at = @At(value = "INVOKE", target = "Lorg/lwjgl/glfw/GLFW;glfwSwapBuffers(J)V", remap = false))
	private void swiftframe$show(long window, Operation<Void> original) {
		if (!ExtraFrames.running()) {
			long start = System.nanoTime();
			original.call(window);
			ExtraFrames.showed(System.nanoTime() - start);
		}
	}
}
