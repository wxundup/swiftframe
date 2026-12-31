package swiftframe.mixin.terrain;

import net.caffeinemc.mods.sodium.client.gl.device.MultiDrawBatch;
import org.lwjgl.opengl.GL15C;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import swiftframe.terrain.IndirectBatch;

@Mixin(value = MultiDrawBatch.class, remap = false)
abstract class MultiDrawBatchMixin implements IndirectBatch {
	@Unique
	private int swiftframe$buffer;
	@Unique
	private boolean swiftframe$uploaded;

	@Inject(method = "clear", at = @At("HEAD"))
	private void swiftframe$clear(CallbackInfo ci) {
		this.swiftframe$uploaded = false;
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
