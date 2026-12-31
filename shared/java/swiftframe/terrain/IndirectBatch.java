package swiftframe.terrain;

import org.lwjgl.opengl.ARBMultiDrawIndirect;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL15C;
import org.lwjgl.opengl.GL40C;
import org.lwjgl.system.MemoryUtil;

/**
 * Sodium keeps each region's list of draws until the visible sections change, but passes it from client memory, so
 * the driver walks and copies the whole list every frame. Here the list lives in a GPU buffer that is only written
 * when Sodium rebuilds it, and drawing it is a single call. Draw order and contents stay the same.
 */
public interface IndirectBatch {
	int COMMAND = 20;
	int UNSIGNED_INT = 0x1405;

	/** From 26.2 on Sodium draws through the game, so the batch being drawn is noted here on the way. */
	final class Current {
		public static IndirectBatch batch;

		private Current() {
		}
	}

	int swiftframe$buffer();

	void swiftframe$setBuffer(int buffer);

	boolean swiftframe$uploaded();

	void swiftframe$setUploaded(boolean uploaded);

	final class Support {
		static final boolean AVAILABLE = GL.getCapabilities().GL_ARB_multi_draw_indirect && GL.getCapabilities().GL_ARB_draw_indirect;
		private static long scratch;
		private static int scratchSize;

		private Support() {
		}
	}

	static boolean available() {
		return Support.AVAILABLE;
	}

	/** Draws the list, given Sodium's own arrays of index counts, byte offsets of the first index and base vertices. */
	static void draw(IndirectBatch self, int size, long counts, long offsets, long vertices, int mode, int indexType) {
		int buffer = self.swiftframe$buffer();
		if (buffer == 0) {
			buffer = GL15C.glGenBuffers();
			self.swiftframe$setBuffer(buffer);
		}
		GL15C.glBindBuffer(GL40C.GL_DRAW_INDIRECT_BUFFER, buffer);
		if (!self.swiftframe$uploaded()) {
			upload(size, counts, offsets, vertices);
			self.swiftframe$setUploaded(true);
		}
		ARBMultiDrawIndirect.nglMultiDrawElementsIndirect(mode, indexType, 0L, size, 0);
		GL15C.glBindBuffer(GL40C.GL_DRAW_INDIRECT_BUFFER, 0);
	}

	private static void upload(int size, long counts, long offsets, long vertices) {
		int bytes = size * COMMAND;
		if (Support.scratchSize < bytes) {
			Support.scratch = MemoryUtil.nmemRealloc(Support.scratch, bytes * 2L);
			Support.scratchSize = bytes * 2;
		}
		long out = Support.scratch;
		for (int i = 0; i < size; i++, out += COMMAND) {
			MemoryUtil.memPutInt(out, MemoryUtil.memGetInt(counts + i * 4L));
			MemoryUtil.memPutInt(out + 4, 1);
			MemoryUtil.memPutInt(out + 8, (int) (MemoryUtil.memGetAddress(offsets + i * 8L) >>> 2));
			MemoryUtil.memPutInt(out + 12, MemoryUtil.memGetInt(vertices + i * 4L));
			MemoryUtil.memPutInt(out + 16, 0);
		}
		GL15C.nglBufferData(GL40C.GL_DRAW_INDIRECT_BUFFER, bytes, Support.scratch, GL15C.GL_STATIC_DRAW);
	}
}
