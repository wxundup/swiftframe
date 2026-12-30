package framelift.mixin.present;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.renderpearl.backend.opengl.DirectStateAccess;
import framelift.present.Frames;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "com.mojang.renderpearl.backend.opengl.GlCommandEncoder")
abstract class GlCommandEncoderMixin {
	/** The game has just set up its framebuffer and state for this copy. */
	@WrapOperation(method = "presentTexture", at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/backend/opengl/DirectStateAccess;blitFrameBuffers(IIIIIIIIIIII)V"))
	private void framelift$capture(DirectStateAccess dsa, int from, int to, int x0, int y0, int x1, int y1, int toX0, int toY0, int toX1, int toY1, int mask, int filter, Operation<Void> original) {
		boolean whole = x0 == 0 && y0 == 0 && toX0 == 0 && toY0 == 0 && x1 == toX1 && y1 == toY1;
		if (!whole || !Frames.capture(from, x1, y1)) {
			original.call(dsa, from, to, x0, y0, x1, y1, toX0, toY0, toX1, toY1, mask, filter);
		}
	}
}
