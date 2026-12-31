package swiftframe.mixin.bench;

import com.mojang.blaze3d.platform.Window;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import swiftframe.bench.Bench;

@Mixin(Window.class)
abstract class WindowBenchMixin {
	/** An unattended benchmark must not take the keyboard away from whoever uses the PC. */
	@Inject(method = "createWindow", at = @At("HEAD"))
	private void swiftframe$noFocus(CallbackInfoReturnable<Long> cir) {
		if (Bench.UNATTENDED) {
			GLFW.glfwWindowHint(GLFW.GLFW_FOCUSED, GLFW.GLFW_FALSE);
			GLFW.glfwWindowHint(GLFW.GLFW_FOCUS_ON_SHOW, GLFW.GLFW_FALSE);
			// Without a title bar the picture gets exactly the requested size.
			GLFW.glfwWindowHint(GLFW.GLFW_DECORATED, GLFW.GLFW_FALSE);
		}
	}
}
