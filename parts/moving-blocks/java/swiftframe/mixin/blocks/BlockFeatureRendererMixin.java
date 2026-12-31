package swiftframe.mixin.blocks;

import com.llamalad7.mixinextras.sugar.Local;
import swiftframe.Opt;
import net.minecraft.client.renderer.SubmitNodeCollection;
import net.minecraft.client.renderer.feature.BlockFeatureRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** With Fabric API and Sodium installed, the game prepares a whole block renderer here even when nothing moves. */
@Mixin(BlockFeatureRenderer.class)
abstract class BlockFeatureRendererMixin {
	@Inject(method = "renderMovingBlockSubmits", at = @At("HEAD"), cancellable = true)
	private void swiftframe$skipEmpty(CallbackInfo ci, @Local(argsOnly = true) SubmitNodeCollection nodes) {
		if (Opt.SKIP_EMPTY_BLOCKS.on && nodes.getMovingBlockSubmits().isEmpty()) {
			ci.cancel();
		}
	}
}
