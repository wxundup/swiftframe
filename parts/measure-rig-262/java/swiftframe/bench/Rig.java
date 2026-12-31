package swiftframe.bench;

import com.mojang.blaze3d.platform.NativeImage;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.InteractionHand;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWCursorPosCallback;

final class Rig {
	private Rig() {
	}

	static void picture(Minecraft mc, Consumer<NativeImage> to) {
		Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(), to);
	}

	static void firstSlot(Minecraft mc) {
		mc.player.getInventory().setSelectedSlot(0);
	}

	private static volatile GLFWCursorPosCallback game;

	/** From now on the real mouse does nothing. */
	static void takeMouse(Minecraft mc) {
		game = GLFW.glfwSetCursorPosCallback(mc.getWindow().handle(), null);
	}

	static void move(Minecraft mc, double x, double y) {
		game.invoke(mc.getWindow().handle(), x, y);
	}

	static void open(Minecraft mc, Screen screen) {
		mc.gui.setScreen(screen);
	}

	static Screen screen(Minecraft mc) {
		return mc.gui.screen();
	}

	/** 0 when the arm rests. */
	static float swinging(Minecraft mc) {
		return mc.player.swinging ? Math.max(0.01F, mc.player.attackAnim) : mc.player.attackAnim;
	}

	static void swing(Minecraft mc) {
		mc.player.swing(InteractionHand.MAIN_HAND);
	}

	/** 0 to 1, between ticks too. */
	static float swing(Minecraft mc, float partial) {
		return mc.player.getAttackAnim(partial);
	}
}
