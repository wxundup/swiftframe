package swiftframe.bench;

import com.mojang.blaze3d.platform.NativeImage;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.component.SwingAnimation;
import org.lwjgl.sdl.SDLEvents;
import org.lwjgl.sdl.SDLVideo;
import org.lwjgl.sdl.SDL_Event;

public final class Rig {
	private Rig() {
	}

	static void picture(Minecraft mc, Consumer<NativeImage> to) {
		Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(), to);
	}

	static void firstSlot(Minecraft mc) {
		mc.player.getInventory().setSelectedSlot(0);
	}

	public static final int FAKE = 77;
	private static double lastX, lastY;

	/** From now on the real mouse does nothing, see SdlCheckMixin. */
	static void takeMouse(Minecraft mc) {
	}

	/** The same way SDL reports a real mouse, on the thread that calls this. */
	static void move(Minecraft mc, double x, double y) {
		try (SDL_Event e = SDL_Event.calloc()) {
			e.motion().type(SDLEvents.SDL_EVENT_MOUSE_MOTION).windowID(SDLVideo.SDL_GetWindowID(mc.getWindow().handle())).which(FAKE).x((float) x).y((float) y).xrel((float) (x - lastX)).yrel((float) (y - lastY));
			lastX = x;
			lastY = y;
			SDLEvents.SDL_PushEvent(e);
		}
	}

	static void open(Minecraft mc, Screen screen) {
		mc.gui.setScreen(screen);
	}

	static Screen screen(Minecraft mc) {
		return mc.gui.screen();
	}

	/** 0 when the arm rests. */
	static float swinging(Minecraft mc) {
		return mc.player.isSwinging() ? Math.max(0.01F, mc.player.getSwingAnimation(1)) : 0;
	}

	static void swing(Minecraft mc) {
		mc.player.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, false);
	}

	/** 0 to 1, between ticks too. */
	static float swing(Minecraft mc, float partial) {
		return mc.player.getSwingAnimation(partial);
	}
}
