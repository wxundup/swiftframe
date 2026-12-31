package swiftframe.mixin.present;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import swiftframe.bench.Frames;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "com.mojang.blaze3d.opengl.GlDevice")
abstract class GlDeviceMixin {
	@WrapOperation(method = "presentFrame", at = @At(value = "INVOKE", target = "Lorg/lwjgl/glfw/GLFW;glfwSwapBuffers(J)V", remap = false))
	private void swiftframe$swap(long window, Operation<Void> original) {
		if (!Frames.beforeSwap()) {
			original.call(window);
			Frames.afterSwap();
		}
	}
}
