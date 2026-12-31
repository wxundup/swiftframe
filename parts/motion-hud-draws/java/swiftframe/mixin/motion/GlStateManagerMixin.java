package swiftframe.mixin.motion;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.platform.GlStateManager;
import swiftframe.motion.Passes;
import org.lwjgl.opengl.GL11C;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Every piece of the HUD passes through here. */
@Mixin(GlStateManager.class)
abstract class GlStateManagerMixin {
	@Inject(method = "_drawElements", at = @At("TAIL"))
	private static void swiftframe$draw(int mode, int count, int type, long offset, CallbackInfo ci) {
		Passes.repeat(() -> GL11C.glDrawElements(mode, count, type, offset), false);
	}

	@Inject(method = "_clear", at = @At("TAIL"))
	private static void swiftframe$clear(CallbackInfo ci, @Local(argsOnly = true) int what) {
		if ((what & GL11C.GL_DEPTH_BUFFER_BIT) != 0) {
			Passes.repeat(() -> GL11C.glClear(GL11C.GL_DEPTH_BUFFER_BIT), true);
		}
	}
}
