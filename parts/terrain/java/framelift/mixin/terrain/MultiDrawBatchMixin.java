package framelift.mixin.terrain;

import net.caffeinemc.mods.sodium.client.gl.device.MultiDrawBatch;
import org.lwjgl.opengl.GL15C;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import framelift.terrain.IndirectBatch;

@Mixin(value = MultiDrawBatch.class, remap = false)
abstract class MultiDrawBatchMixin implements IndirectBatch {
	@Unique
	private int framelift$buffer;
	@Unique
	private boolean framelift$uploaded;

	@Inject(method = "clear", at = @At("HEAD"))
	private void framelift$clear(CallbackInfo ci) {
		this.framelift$uploaded = false;
	}

	@Inject(method = "delete", at = @At("HEAD"))
	private void framelift$delete(CallbackInfo ci) {
		if (this.framelift$buffer != 0) {
			GL15C.glDeleteBuffers(this.framelift$buffer);
			this.framelift$buffer = 0;
		}
	}

	@Override
	public int framelift$buffer() {
		return this.framelift$buffer;
	}

	@Override
	public void framelift$setBuffer(int buffer) {
		this.framelift$buffer = buffer;
	}

	@Override
	public boolean framelift$uploaded() {
		return this.framelift$uploaded;
	}

	@Override
	public void framelift$setUploaded(boolean uploaded) {
		this.framelift$uploaded = uploaded;
	}
}
