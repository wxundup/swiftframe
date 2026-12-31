package swiftframe.mixin.motion;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import swiftframe.motion.Motion;
import swiftframe.motion.MotionBlur;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandRenderer.class)
abstract class ItemInHandRendererMixin {
	@Inject(method = "renderItem", at = @At("HEAD"))
	private void swiftframe$pose(CallbackInfo ci, @Local(argsOnly = true) ItemStack stack, @Local(argsOnly = true) ItemDisplayContext where, @Local(argsOnly = true) PoseStack pose) {
		if (Motion.blur && !stack.isEmpty() && where.firstPerson()) {
			MotionBlur.hand(where == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND ? 0 : 1, stack, pose.last().pose());
		}
	}
}
