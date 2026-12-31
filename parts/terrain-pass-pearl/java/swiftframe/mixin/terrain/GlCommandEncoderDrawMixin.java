package swiftframe.mixin.terrain;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import swiftframe.terrain.IndirectBatch;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "com.mojang.renderpearl.backend.opengl.GlCommandEncoder", remap = false)
abstract class GlCommandEncoderDrawMixin {
	@WrapOperation(method = "executeDraws", at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL33C;nglMultiDrawElementsBaseVertex(IJIJIJ)V"))
	private void swiftframe$indirect(int mode, long counts, int type, long offsets, int size, long vertices, Operation<Void> original) {
		IndirectBatch batch = IndirectBatch.Current.batch;
		if (batch != null && type == IndirectBatch.UNSIGNED_INT) {
			IndirectBatch.draw(batch, size, counts, offsets, vertices, mode, type);
		} else {
			original.call(mode, counts, type, offsets, size, vertices);
		}
	}
}
