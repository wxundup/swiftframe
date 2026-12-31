package swiftframe.mixin.motion;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.systems.RenderSystem;
import swiftframe.motion.ExtraFrames;
import swiftframe.motion.Mouse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RenderSystem.class)
abstract class RenderSystemMixin {
	@WrapOperation(method = "flipFrame", at = @At(value = "INVOKE", target = "Lorg/lwjgl/glfw/GLFW;glfwSwapBuffers(J)V", remap = false))
	private static void swiftframe$show(long window, Operation<Void> original) {
		if (!ExtraFrames.running()) {
			long start = System.nanoTime();
			original.call(window);
			ExtraFrames.showed(System.nanoTime() - start);
		}
	}

	@Inject(method = "pollEvents", at = @At("HEAD"))
	private static void swiftframe$before(CallbackInfo ci) {
		Mouse.beforePoll();
	}

	@Inject(method = "pollEvents", at = @At("TAIL"))
	private static void swiftframe$after(CallbackInfo ci) {
		Mouse.afterPoll();
	}
}
