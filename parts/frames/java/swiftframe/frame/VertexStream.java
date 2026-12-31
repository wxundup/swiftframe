package swiftframe.frame;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.systems.RenderSystem;
import java.nio.ByteBuffer;
import net.minecraft.client.renderer.MappableRingBuffer;
import org.lwjgl.system.MemoryUtil;

/**
 * Vertices that are drawn once and thrown away. The game writes each batch over the previous one in the same buffer,
 * and the driver has to stop and sort that out every time. Here the batches of a frame go one after another into a
 * mapped buffer, with one buffer per frame in flight.
 */
public final class VertexStream {
	private static final int USAGE = GpuBuffer.USAGE_MAP_WRITE | GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_INDEX;
	private static final int MAX = 64 << 20;

	private static MappableRingBuffer ring;
	private static int used, wanted, capacity = 1 << 20;

	private VertexStream() {
	}

	/** Returns the offset in elements, or -1 when the batch does not fit and the game's own path should be used. */
	public static int write(ByteBuffer data, int elementSize) {
		int size = data.remaining();
		// Some shaders look at the vertex number within a line or quad, so batches start at a multiple of four.
		int unit = elementSize * 4;
		int offset = (used + unit - 1) / unit * unit;
		wanted += size + unit;
		if (size == 0 || offset + (long) size > capacity) {
			return -1;
		}
		if (ring == null) {
			ring = new MappableRingBuffer(() -> "SwiftFrame vertex stream", USAGE, capacity);
		}
		try (GpuBuffer.MappedView view = RenderSystem.getDevice().createCommandEncoder().mapBuffer(ring.currentBuffer().slice(offset, size), false, true)) {
			MemoryUtil.memCopy(data, view.data());
		}
		used = offset + size;
		return offset / elementSize;
	}

	public static GpuBuffer buffer() {
		return ring.currentBuffer();
	}

	public static void endFrame() {
		if (wanted > capacity && capacity < MAX) {
			capacity = Math.min(MAX, Integer.highestOneBit(wanted) * 4);
			if (ring != null) {
				ring.close();
				ring = null;
			}
		} else if (used > 0) {
			ring.rotate();
		}
		used = 0;
		wanted = 0;
	}
}
