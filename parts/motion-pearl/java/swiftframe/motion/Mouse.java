package swiftframe.motion;

import org.lwjgl.sdl.SDLEvents;
import org.lwjgl.sdl.SDL_Event;
import org.lwjgl.sdl.SDL_EventFilter;

/**
 * Where the mouse is now, for the versions of the game that use SDL. SDL reads the mouse on a thread of its own and tells
 * every listener right away, while the game only sees the movement at its next frame. This one just adds it up.
 */
public final class Mouse {
	private static final Object LOCK = new Object();
	private static double x, y;
	/** What the game has been given of that. Only its own thread uses these. */
	private static double usedX, usedY;
	private static SDL_EventFilter listener;
	private static boolean listening;

	private Mouse() {
	}

	private static boolean event(long data, long address) {
		if (SDL_Event.ntype(address) == SDLEvents.SDL_EVENT_MOUSE_MOTION) {
			var motion = SDL_Event.nmotion(address);
			synchronized (LOCK) {
				x += motion.xrel();
				y += motion.yrel();
			}
		}
		return true;
	}

	/** The game gets this movement now. */
	public static void delivered(double byX, double byY) {
		if (listening) {
			usedX += byX;
			usedY += byY;
		}
	}

	/** The game has read its events. */
	public static void polled() {
		if (!ExtraFrames.running()) {
			return;
		}
		if (!listening) {
			if (listener == null) {
				listener = SDL_EventFilter.create(Mouse::event);
			}
			listening = SDLEvents.SDL_AddEventWatch(listener, 0);
		}
		double nowX, nowY;
		synchronized (LOCK) {
			nowX = x;
			nowY = y;
		}
		// Nothing is on its way, so the game has everything. Events that something else took away must not add up.
		if (!SDLEvents.SDL_HasEvent(SDLEvents.SDL_EVENT_MOUSE_MOTION)) {
			usedX = nowX;
			usedY = nowY;
		}
	}

	public static double usedX() {
		return usedX;
	}

	public static double usedY() {
		return usedY;
	}

	/** Any thread. False when unknown. */
	static boolean read(double[] to) {
		synchronized (LOCK) {
			to[0] = x;
			to[1] = y;
		}
		return true;
	}

	static void forget() {
		if (listening) {
			SDLEvents.SDL_RemoveEventWatch(listener, 0);
			listening = false;
		}
	}
}
