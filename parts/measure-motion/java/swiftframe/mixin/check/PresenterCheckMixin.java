package swiftframe.mixin.check;

import swiftframe.bench.MotionCheck;
import swiftframe.motion.MouseFeed;
import org.lwjgl.opengl.GL11C;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Looks at the pictures that really reach the screen, without a hook in the released code. */
@Mixin(targets = "swiftframe.motion.ExtraFrames$Presenter", remap = false)
abstract class PresenterCheckMixin {
	@Shadow
	private MouseFeed.View last;

	@Inject(method = "show", at = @At(value = "INVOKE", target = "Lswiftframe/motion/Game;swap(J)V"))
	private void swiftframe$shown(CallbackInfo ci) {
		int[] viewport = new int[4];
		GL11C.glGetIntegerv(GL11C.GL_VIEWPORT, viewport);
		MotionCheck.shown(viewport[2], viewport[3], this.last == null ? 0 : this.last.yaw());
	}
}
