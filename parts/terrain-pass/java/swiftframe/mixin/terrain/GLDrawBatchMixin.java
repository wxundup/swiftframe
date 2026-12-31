package swiftframe.mixin.terrain;

import swiftframe.Opt;
import swiftframe.terrain.IndirectBatch;
import net.caffeinemc.mods.sodium.client.gpu.device.batch.GLDrawBatch;
import net.caffeinemc.mods.sodium.client.gpu.device.context.DrawContext;
import org.lwjgl.opengl.GL15C;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = GLDrawBatch.class, remap = false)
abstract class GLDrawBatchMixin implements IndirectBatch {
	@Unique
	private int swiftframe$buffer;
	@Unique
	private boolean swiftframe$uploaded;

	@Inject(method = "put", at = @At("HEAD"))
	private void swiftframe$changed(int index, int count, int vertex, long offset, CallbackInfo ci) {
		this.swiftframe$uploaded = false;
	}

	@Inject(method = "draw", at = @At("HEAD"))
	private void swiftframe$before(DrawContext context, CallbackInfo ci) {
		Current.batch = Opt.TERRAIN_INDIRECT.on && IndirectBatch.available() ? this : null;
	}

	@Inject(method = "draw", at = @At("RETURN"))
	private void swiftframe$after(DrawContext context, CallbackInfo ci) {
		Current.batch = null;
	}

	@Inject(method = "delete", at = @At("HEAD"))
	private void swiftframe$delete(CallbackInfo ci) {
		if (this.swiftframe$buffer != 0) {
			GL15C.glDeleteBuffers(this.swiftframe$buffer);
			this.swiftframe$buffer = 0;
		}
	}

	@Override
	public int swiftframe$buffer() {
		return this.swiftframe$buffer;
	}

	@Override
	public void swiftframe$setBuffer(int buffer) {
		this.swiftframe$buffer = buffer;
	}

	@Override
	public boolean swiftframe$uploaded() {
		return this.swiftframe$uploaded;
	}

	@Override
	public void swiftframe$setUploaded(boolean uploaded) {
		this.swiftframe$uploaded = uploaded;
	}
}
