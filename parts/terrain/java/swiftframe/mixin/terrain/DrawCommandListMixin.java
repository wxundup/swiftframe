package swiftframe.mixin.terrain;

import net.caffeinemc.mods.sodium.client.gl.device.MultiDrawBatch;
import net.caffeinemc.mods.sodium.client.gl.tessellation.GlIndexType;
import org.lwjgl.opengl.GL11C;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import swiftframe.Opt;
import swiftframe.terrain.IndirectBatch;

@Mixin(targets = "net.caffeinemc.mods.sodium.client.gl.device.GLRenderDevice$ImmediateDrawCommandList", remap = false)
abstract class DrawCommandListMixin {
	@Inject(method = "multiDrawElementsBaseVertex", at = @At("HEAD"), cancellable = true)
	private void swiftframe$indirect(MultiDrawBatch batch, GlIndexType type, CallbackInfo ci) {
		if (Opt.TERRAIN_INDIRECT.on && type == GlIndexType.UNSIGNED_INT && IndirectBatch.available()) {
			// Sodium only ever draws its chunk meshes as triangles.
			IndirectBatch.draw((IndirectBatch) (Object) batch, batch.size, batch.pElementCount, batch.pElementPointer, batch.pBaseVertex, GL11C.GL_TRIANGLES, type.getFormatId());
			ci.cancel();
		}
	}
}
