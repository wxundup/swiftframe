package swiftframe.mixin.motion;

import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import swiftframe.motion.Motion;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.Projection;
import net.minecraft.client.renderer.state.OptionsRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
abstract class GameRendererMixin {
	@Shadow
	@Final
	private Projection hudProjection;

	/** The world is drawn, the hand is next. */
	@WrapOperation(method = "renderLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;render3dHud(Lnet/minecraft/client/renderer/state/level/CameraRenderState;Lnet/minecraft/client/renderer/state/level/PlayerRenderState;Lnet/minecraft/client/renderer/state/OptionsRenderState;Z)V"))
	private void swiftframe$world(GameRenderer self, CameraRenderState camera, PlayerRenderState player, OptionsRenderState options, boolean ownDepth, Operation<Void> original, @Local Matrix4f projection) {
		// While a post effect runs, such as a spectated creeper, the depth of the hand is kept somewhere else.
		if (ownDepth) {
			Motion.skipWorld();
		} else {
			Motion.worldDone(camera.pos, camera.yRot, camera.xRot, projection, camera.viewRotationMatrix);
		}
		original.call(self, camera, player, options, ownDepth);
	}

	/** Outlines and screen effects are in the picture, the HUD is not. */
	@Inject(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/fog/FogRenderer;endFrame()V"))
	private void swiftframe$scene(CallbackInfo ci) {
		Motion.sceneDone(this.hudProjection.getMatrix(new Matrix4f()));
	}
}
