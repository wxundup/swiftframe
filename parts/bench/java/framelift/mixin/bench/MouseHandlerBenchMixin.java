package framelift.mixin.bench;

import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import framelift.bench.Bench;

/** Windows sends the mouse wheel to whatever window is under the pointer, which would change the test. */
@Mixin(MouseHandler.class)
abstract class MouseHandlerBenchMixin {
	@Inject(method = {"onScroll", "onButton", "onMove"}, at = @At("HEAD"), cancellable = true)
	private void framelift$ignore(CallbackInfo ci) {
		if (Bench.UNATTENDED) {
			ci.cancel();
		}
	}
}
