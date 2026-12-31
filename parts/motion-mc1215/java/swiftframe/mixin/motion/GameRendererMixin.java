package swiftframe.mixin.motion;

import com.llamalad7.mixinextras.sugar.Local;
import swiftframe.motion.Motion;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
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
	private Camera mainCamera;

	@Shadow
	private native float getFov(Camera camera, float partialTick, boolean world);

	@Shadow
	public native Matrix4f getProjectionMatrix(float fov);

	/** The world is drawn. Next the game clears its depth to draw the hand on top. */
	@Inject(method = "renderLevel", at = @At(value = "INVOKE_STRING", target = "Lnet/minecraft/util/profiling/ProfilerFiller;popPush(Ljava/lang/String;)V", args = "ldc=hand"))
	private void swiftframe$world(DeltaTracker delta, CallbackInfo ci, @Local(ordinal = 0) Matrix4f projection) {
		Camera c = this.mainCamera;
		Motion.worldDone(c.getPosition(), c.getYRot(), c.getXRot(), projection, new Matrix4f().rotation(c.rotation().conjugate(new Quaternionf())));
	}

	/** Outlines and screen effects are in the picture, the HUD is not. */
	@Inject(method = "render", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/CommandEncoder;clearDepthTexture(Lcom/mojang/blaze3d/textures/GpuTexture;D)V", ordinal = 0))
	private void swiftframe$scene(DeltaTracker delta, boolean advance, CallbackInfo ci) {
		Motion.sceneDone(this.getProjectionMatrix(this.getFov(this.mainCamera, delta.getGameTimeDeltaPartialTick(true), false)));
	}
}
