package framelift.mixin.core;

import framelift.bench.Smoke;
import framelift.present.FlipPresenter;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class MinecraftMixin {
	@Inject(method = "close", at = @At("HEAD"))
	private void framelift$close(CallbackInfo ci) {
		FlipPresenter.close();
	}

	@Inject(method = "runTick", at = @At("TAIL"))
	private void framelift$frame(boolean render, CallbackInfo ci) {
		if (Smoke.ACTIVE) {
			Smoke.frame();
		}
	}
}
