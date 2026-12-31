package swiftframe.motion;

import com.mojang.blaze3d.pipeline.RenderTarget;
import net.minecraft.client.Minecraft;
import org.lwjgl.opengl.WGL;
import org.lwjgl.system.windows.GDI32;

/** The few things every Minecraft version does its own way. */
final class Game {
	private Game() {
	}

	static float partialTick(Minecraft mc) {
		return mc.getTimer().getGameTimeDeltaPartialTick(false);
	}

	static boolean minimized(Minecraft mc) {
		return mc.getWindow().getWidth() == 0 || mc.getWindow().getHeight() == 0;
	}

	/** No menu, inventory or loading screen is open. */
	static boolean playing(Minecraft mc) {
		return mc.screen == null && mc.getOverlay() == null;
	}

	/** 0 when unknown. */
	static int refreshRate(Minecraft mc) {
		var monitor = mc.getWindow().findBestMonitor();
		return monitor == null ? 0 : monitor.getCurrentMode().getRefreshRate();
	}

	static void setVsync(Minecraft mc, boolean on) {
		mc.getWindow().updateVsync(on);
	}

	static boolean openGl() {
		return true;
	}

	static int color(RenderTarget t) {
		return t.getColorTextureId();
	}

	static int depth(RenderTarget t) {
		return t.getDepthTextureId();
	}

	/** Null when the HUD is not drawn to targets of the game. */
	static RenderTarget layer(String name, int width, int height) {
		return null;
	}

	static long context() {
		return WGL.wglGetCurrentContext();
	}

	static boolean makeCurrent(long device, long context) {
		return WGL.wglMakeCurrent(device, context);
	}

	static void deleteContext(long context) {
		WGL.wglDeleteContext(context);
	}

	static void swap(long device) {
		GDI32.SwapBuffers(device);
	}
}
