package swiftframe.mixin.bench;

import net.minecraft.client.Options;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import swiftframe.bench.Bench;

/** The benchmark mutes the sound and fixes the view distance, which must not end up in the player's settings. */
@Mixin(Options.class)
abstract class OptionsBenchMixin {
	@Inject(method = "save", at = @At("HEAD"), cancellable = true)
	private void swiftframe$keep(CallbackInfo ci) {
		if (Bench.UNATTENDED) {
			ci.cancel();
		}
	}
}
