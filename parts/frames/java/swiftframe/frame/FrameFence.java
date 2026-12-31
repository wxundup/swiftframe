package swiftframe.frame;

import com.mojang.blaze3d.buffers.GpuFence;
import org.lwjgl.opengl.GL32C;

/**
 * One GPU fence shared by every ring buffer that moves on during a frame. It is placed at the end of the frame, after
 * all work it has to cover. If somebody waits for it earlier, it is placed right then and the rest of the frame gets a
 * new one, so a buffer that goes round several times in one frame stays correct.
 */
public final class FrameFence implements GpuFence {
	private static FrameFence open = new FrameFence();

	private long sync;
	private boolean done;
	private int users;

	private FrameFence() {
	}

	public static GpuFence join() {
		open.users++;
		return open;
	}

	public static void endFrame() {
		if (open.users > 0) {
			open.place();
		}
	}

	private void place() {
		this.sync = GL32C.glFenceSync(GL32C.GL_SYNC_GPU_COMMANDS_COMPLETE, 0);
		open = new FrameFence();
	}

	@Override
	public boolean awaitCompletion(long timeout) {
		if (this.done) {
			return true;
		}
		if (this == open) {
			this.place();
		}
		int result = GL32C.glClientWaitSync(this.sync, GL32C.GL_SYNC_FLUSH_COMMANDS_BIT, timeout);
		if (result == GL32C.GL_TIMEOUT_EXPIRED) {
			return false;
		}
		if (result == GL32C.GL_WAIT_FAILED) {
			throw new IllegalStateException("Failed to wait for the GPU");
		}
		this.done = true;
		this.free();
		return true;
	}

	@Override
	public void close() {
		if (--this.users == 0) {
			this.free();
		}
	}

	private void free() {
		if (this.sync != 0) {
			GL32C.glDeleteSync(this.sync);
			this.sync = 0;
		}
	}
}
