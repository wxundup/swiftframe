package framelift.mixin.present;

import com.mojang.blaze3d.pipeline.RenderTarget;
import framelift.bench.Frames;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Sodium replaces this copy as well, so this runs ahead of it. */
@Mixin(value = RenderTarget.class, priority = 500)
abstract class RenderTargetMixin {
	@Shadow
	public int frameBufferId, width, height;

	@Inject(method = "blitToScreen(IIZ)V", at = @At("HEAD"))
	private void framelift$capture(int screenWidth, int screenHeight, boolean noBlend, CallbackInfo ci) {
		if (noBlend && (Object) this == Minecraft.getInstance().getMainRenderTarget() && this.width == screenWidth && this.height == screenHeight) {
			Frames.picture(this.frameBufferId, this.width, this.height);
		}
	}
}
