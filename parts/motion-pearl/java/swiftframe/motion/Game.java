package swiftframe.motion;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import org.lwjgl.opengl.WGL;
import org.lwjgl.sdl.SDLVideo;
import org.lwjgl.system.windows.GDI32;

/** The few things every Minecraft version does its own way. */
final class Game {
	private Game() {
	}

	static float partialTick(Minecraft mc) {
		return mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
	}

	static boolean minimized(Minecraft mc) {
		return mc.getWindow().isIconified();
	}

	/** No menu, inventory or loading screen is open. */
	static boolean playing(Minecraft mc) {
		return mc.gui.screen() == null && mc.gui.overlay() == null;
	}

	/** 0 when unknown. */
	static int refreshRate(Minecraft mc) {
		var monitor = mc.getWindow().findBestMonitor();
		return monitor == null ? 0 : Math.round(monitor.currentMode().getRefreshRate());
	}

	static void setVsync(Minecraft mc, boolean on) {
		SDLVideo.SDL_GL_SetSwapInterval(on ? 1 : 0);
	}

	static boolean openGl() {
		return RenderSystem.getDevice().getDeviceInfo().backendName().equals("OpenGL");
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
