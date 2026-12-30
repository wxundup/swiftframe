package framelift.mixin.bench;

import net.minecraft.client.Minecraft;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.util.profiling.SingleTickProfiler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import framelift.bench.Bench;
import framelift.bench.PhaseProfiler;

@Mixin(Minecraft.class)
abstract class MinecraftBenchMixin {
	@Inject(method = "runTick", at = @At("HEAD"))
	private void framelift$frameStart(boolean advance, CallbackInfo ci) {
		if (Bench.active) {
			Bench.frame();
		}
	}

	@Inject(method = "constructProfiler", at = @At("HEAD"), cancellable = true)
	private void framelift$profiler(boolean chart, SingleTickProfiler tick, CallbackInfoReturnable<ProfilerFiller> cir) {
		PhaseProfiler p = Bench.profiler;
		if (p != null) {
			cir.setReturnValue(p);
		}
	}
}
