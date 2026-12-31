package swiftframe.motion;

import net.minecraft.client.Minecraft;

/** Lets the measuring build see how far the game is between two ticks. */
public final class Clock {
	private Clock() {
	}

	public static float partialTick() {
		return Game.partialTick(Minecraft.getInstance());
	}
}
