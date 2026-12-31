package swiftframe.mixin.motion;

import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalDoubleRef;
import swiftframe.motion.ExtraFrames;
import swiftframe.motion.Mouse;
import swiftframe.motion.MouseFeed;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Reads how far the game turned the player for which mouse movement. Changes nothing. */
@Mixin(MouseHandler.class)
abstract class MouseHandlerMixin {
	@Shadow
	@Final
	private Minecraft minecraft;
	@Shadow
	private double accumulatedDX, accumulatedDY;

	@Inject(method = "onMove", at = @At("HEAD"))
	private void swiftframe$moved(long window, double x, double y, double byX, double byY, CallbackInfo ci) {
		Mouse.delivered(byX, byY);
	}

	@Inject(method = "handleAccumulatedMovement", at = @At("HEAD"))
	private void swiftframe$before(CallbackInfo ci, @Share("dx") LocalDoubleRef dx, @Share("dy") LocalDoubleRef dy) {
		if (ExtraFrames.running() && this.minecraft.player != null) {
			dx.set(this.accumulatedDX);
			dy.set(this.accumulatedDY);
			MouseFeed.beforeTurn(this.minecraft.player.getYRot(), this.minecraft.player.getXRot());
		}
	}

	@Inject(method = "handleAccumulatedMovement", at = @At("TAIL"))
	private void swiftframe$after(CallbackInfo ci, @Share("dx") LocalDoubleRef dx, @Share("dy") LocalDoubleRef dy) {
		if (ExtraFrames.running() && this.minecraft.player != null) {
			MouseFeed.afterTurn(this.minecraft.player.getYRot(), this.minecraft.player.getXRot(), dx.get(), dy.get(), Mouse.usedX(), Mouse.usedY());
		}
	}
}
