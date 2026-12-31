package swiftframe.motion;

import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFWCursorPosCallbackI;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.windows.POINT;
import org.lwjgl.system.windows.User32;

/** Where the mouse is now, for the versions of the game that use GLFW. */
public final class Mouse {
	private static volatile double x, y;
	/** Some mods, such as StableFPS, read the mouse on a thread of their own. Then x and y are always fresh. */
	private static volatile boolean live;

	/** Without such a mod the game sees no events while it draws, so the pointer is read from Windows instead. */
	private static volatile int polls;
	private static volatile int baseX, baseY;
	private static volatile double pointerScale = 1;
	private static double polledX, polledY;

	private Mouse() {
	}

	public static GLFWCursorPosCallbackI listen(GLFWCursorPosCallbackI game) {
		return (window, newX, newY) -> {
			x = newX;
			y = newY;
			live = !Minecraft.getInstance().isSameThread();
			game.invoke(window, newX, newY);
		};
	}

	private static boolean pointer(int[] to) {
		if (!ExtraFrames.SUPPORTED) {
			return false;
		}
		try (MemoryStack stack = MemoryStack.stackPush()) {
			POINT p = POINT.malloc(stack);
			if (!User32.GetCursorPos(p)) {
				return false;
			}
			to[0] = p.x();
			to[1] = p.y();
			return true;
		}
	}

	private static final int[] before = new int[2], after = new int[2];

	public static void beforePoll() {
		if (live || !ExtraFrames.running()) {
			return;
		}
		polls++;
		polledX = x;
		polledY = y;
		pointer(before);
	}

	public static void afterPoll() {
		if (live || (polls & 1) == 0) {
			return;
		}
		// Raw mouse input ignores the pointer speed set in Windows, so one pointer pixel can be more or less than one of the game's.
		double pointerMove = Math.hypot(before[0] - baseX, before[1] - baseY), gameMove = Math.hypot(x - polledX, y - polledY);
		if (pointerMove >= 6 && gameMove > 0 && gameMove / pointerMove < 20) {
			pointerScale += (gameMove / pointerMove - pointerScale) * 0.25;
		}
		// The game moves the pointer back to the middle of the window while it reads events.
		if (pointer(after)) {
			baseX = after[0];
			baseY = after[1];
		}
		polls++;
	}

	/** Any thread. False when unknown. */
	static boolean read(double[] to) {
		to[0] = x;
		to[1] = y;
		if (!live) {
			int start = polls;
			int[] p = new int[2];
			if ((start & 1) == 1 || !pointer(p)) {
				return false;
			}
			to[0] += (p[0] - baseX) * pointerScale;
			to[1] += (p[1] - baseY) * pointerScale;
			return polls == start;
		}
		return true;
	}

	static void forget() {
	}
}
