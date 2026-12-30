package framelift.mixin.present;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.pipeline.RenderTarget;
import framelift.present.Frames;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(RenderTarget.class)
abstract class RenderTargetMixin {
	@Shadow
	public int frameBufferId;

	@WrapOperation(method = "blitToScreen", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/platform/GlStateManager;_glBlitFrameBuffer(IIIIIIIIII)V"))
	private void framelift$capture(int x0, int y0, int x1, int y1, int toX0, int toY0, int toX1, int toY1, int mask, int filter, Operation<Void> original) {
		boolean whole = (Object) this == Minecraft.getInstance().getMainRenderTarget() && x1 == toX1 && y1 == toY1;
		if (!whole || !Frames.capture(this.frameBufferId, x1, y1)) {
			original.call(x0, y0, x1, y1, toX0, toY0, toX1, toY1, mask, filter);
		}
	}
}
