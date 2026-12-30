package framelift.mixin.frame;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.buffers.GpuFence;
import com.mojang.blaze3d.systems.CommandEncoder;
import net.minecraft.client.renderer.MappableRingBuffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import framelift.Opt;
import framelift.frame.FrameFence;

@Mixin(MappableRingBuffer.class)
abstract class MappableRingBufferMixin {
	@WrapOperation(method = "rotate", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/CommandEncoder;createFence()Lcom/mojang/blaze3d/buffers/GpuFence;"))
	private GpuFence framelift$share(CommandEncoder encoder, Operation<GpuFence> original) {
		return Opt.SHARED_FENCES.on ? FrameFence.join() : original.call(encoder);
	}
}
