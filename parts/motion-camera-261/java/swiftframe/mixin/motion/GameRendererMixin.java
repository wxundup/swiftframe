package swiftframe.mixin.motion;

import com.llamalad7.mixinextras.sugar.Local;
import swiftframe.motion.Motion;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.Projection;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
abstract class GameRendererMixin {
	@Shadow
	@Final
	private Projection hudProjection;

	/** The game is about to clear the depth of the world to draw the hand on top. */
	@Inject(method = "renderLevel", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/CommandEncoder;clearDepthTexture(Lcom/mojang/blaze3d/textures/GpuTexture;D)V"))
	private void swiftframe$world(DeltaTracker delta, CallbackInfo ci, @Local CameraRenderState camera, @Local Matrix4f projection, @Local Matrix4fc view) {
		Motion.worldDone(camera.pos, camera.yRot, camera.xRot, projection, view);
	}

	/** Outlines and screen effects are in the picture, the HUD is not. */
	@Inject(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/fog/FogRenderer;endFrame()V"))
	private void swiftframe$scene(DeltaTracker delta, boolean advance, CallbackInfo ci) {
		Motion.sceneDone(this.hudProjection.getMatrix(new Matrix4f()));
	}
}
