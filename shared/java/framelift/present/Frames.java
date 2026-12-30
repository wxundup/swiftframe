package framelift.present;

import framelift.Opt;
import framelift.bench.Smoke;
import net.minecraft.client.Minecraft;
import org.lwjgl.opengl.GL11C;

/** What the version-specific hooks call when a frame is finished. */
public final class Frames {
	/** Diagnosis only: renders everything but never shows it, to tell render cost from presentation cost. */
	public static boolean noSwap;

	private Frames() {
	}

	/** The picture is complete in this framebuffer. Returns true when it was taken and the game must not copy it. */
	public static boolean capture(int framebuffer, int width, int height) {
		if (Smoke.ACTIVE) {
			Smoke.picture(framebuffer, width, height);
		}
		if (!Opt.FLIP_PRESENT.on || noSwap) {
			FlipPresenter.hide();
			return false;
		}
		return FlipPresenter.capture(framebuffer, width, height);
	}

	/** Returns true when the frame was shown and the game must not swap. */
	public static boolean swap() {
		if (noSwap) {
			GL11C.glFlush();
			return true;
		}
		return FlipPresenter.submit(Minecraft.getInstance().options.enableVsync().get());
	}
}
