package swiftframe.motion;

/**
 * Knows where the player will be looking once the game gets to the newest mouse movement. It only listens: every
 * event still goes to the game unchanged, and nothing here writes to the mouse, the player or the window.
 */
public final class MouseFeed {
	/** What the game had used of the mouse when it last turned the player, and what one pixel of mouse is worth. */
	private record Turn(double x, double y, float yaw, float pitch, double gainX, double gainY) {
	}

	public record View(float yaw, float pitch) {
	}

	private static volatile Turn turn;

	private static float yawBefore, pitchBefore;
	private static double gainX, gainY;

	private MouseFeed() {
	}

	public static void beforeTurn(float yaw, float pitch) {
		yawBefore = yaw;
		pitchBefore = pitch;
	}

	/** The game has turned the player by the movement dx, dy, and has used the mouse up to usedX, usedY. */
	public static void afterTurn(float yaw, float pitch, double dx, double dy, double usedX, double usedY) {
		// Learned from what the game does, so sensitivity, inverted axes and zoom mods are all in it.
		if (Math.abs(dx) >= 1) {
			gainX = (yaw - yawBefore) / dx;
		}
		if (Math.abs(dy) >= 1 && Math.abs(pitch) < 89.9F) {
			gainY = (pitch - pitchBefore) / dy;
		}
		turn = new Turn(usedX, usedY, yaw, pitch, gainX, gainY);
	}

	/** Any thread. Null when unknown. */
	public static View newest() {
		Turn t = turn;
		if (t == null) {
			return null;
		}
		double[] to = new double[2];
		if (!Mouse.read(to)) {
			return null;
		}
		return new View((float) (t.yaw + (to[0] - t.x) * t.gainX), (float) Math.clamp(t.pitch + (to[1] - t.y) * t.gainY, -90, 90));
	}

	static void forget() {
		turn = null;
		Mouse.forget();
	}
}
