package swiftframe.bench;

import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL33C;

/** Watches how frames are shown, only in the measuring build. The released jar has no hook here. */
public final class Frames {
	/** Diagnosis only: renders everything but never shows it, to tell render cost from presentation cost. */
	public static boolean noSwap;

	private static final int RING = 16;
	private static final int[] queries = new int[RING * 2];
	private static long started, frame;
	/** Totals since the last reset. */
	public static long swapNanos, swaps, gpuNanos, gpuFrames;

	private Frames() {
	}

	public static void reset() {
		swapNanos = swaps = gpuNanos = gpuFrames = 0;
	}

	/** The picture is complete in this framebuffer. */
	public static void picture(int framebuffer, int width, int height) {
		if (Smoke.ACTIVE) {
			Smoke.picture(framebuffer, width, height);
		}
	}

	/** Returns true when the game must not show this frame. */
	public static boolean beforeSwap() {
		if (noSwap) {
			GL11C.glFlush();
			return true;
		}
		if (Smoke.ACTIVE) {
			if (queries[0] == 0) {
				GL33C.glGenQueries(queries);
			} else if (frame > 0) {
				GL33C.glQueryCounter(queries[slot(frame) + 1], GL33C.GL_TIMESTAMP);
			}
			started = System.nanoTime();
		}
		return false;
	}

	public static void afterSwap() {
		if (!Smoke.ACTIVE) {
			return;
		}
		swapNanos += System.nanoTime() - started;
		swaps++;
		int next = slot(++frame);
		if (frame > RING && GL33C.glGetQueryObjecti(queries[next + 1], GL33C.GL_QUERY_RESULT_AVAILABLE) != 0) {
			gpuNanos += GL33C.glGetQueryObjecti64(queries[next + 1], GL33C.GL_QUERY_RESULT) - GL33C.glGetQueryObjecti64(queries[next], GL33C.GL_QUERY_RESULT);
			gpuFrames++;
		}
		GL33C.glQueryCounter(queries[next], GL33C.GL_TIMESTAMP);
	}

	private static int slot(long frame) {
		return (int) (frame % RING) * 2;
	}
}
