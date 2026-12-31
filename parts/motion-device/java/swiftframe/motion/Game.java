package swiftframe.motion;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import org.lwjgl.opengl.WGL;
import org.lwjgl.system.windows.GDI32;

/** The few things every Minecraft version does its own way. */
final class Game {
	private Game() {
	}

	static float partialTick(Minecraft mc) {
		return mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
	}

	static boolean minimized(Minecraft mc) {
		return mc.getWindow().isMinimized();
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
		RenderSystem.getDevice().setVsync(on);
	}

	static boolean openGl() {
		return true;
	}

	static long context() {
		return WGL.wglGetCurrentContext(null);
	}

	static boolean makeCurrent(long device, long context) {
		return WGL.wglMakeCurrent(null, device, context);
	}

	static void deleteContext(long context) {
		WGL.wglDeleteContext(null, context);
	}

	static void swap(long device) {
		GDI32.SwapBuffers(null, device);
	}
}
