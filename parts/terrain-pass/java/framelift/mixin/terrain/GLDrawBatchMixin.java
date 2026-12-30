package framelift.mixin.terrain;

import framelift.Opt;
import framelift.terrain.IndirectBatch;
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
	private int framelift$buffer;
	@Unique
	private boolean framelift$uploaded;

	@Inject(method = "put", at = @At("HEAD"))
	private void framelift$changed(int index, int count, int vertex, long offset, CallbackInfo ci) {
		this.framelift$uploaded = false;
	}

	@Inject(method = "draw", at = @At("HEAD"))
	private void framelift$before(DrawContext context, CallbackInfo ci) {
		Current.batch = Opt.TERRAIN_INDIRECT.on && IndirectBatch.available() ? this : null;
	}

	@Inject(method = "draw", at = @At("RETURN"))
	private void framelift$after(DrawContext context, CallbackInfo ci) {
		Current.batch = null;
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
