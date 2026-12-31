package swiftframe.motion;

import swiftframe.SwiftFrame;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;

/** Settings of the two motion features, the clock they share, and the points in a frame where they take part. */
public final class Motion {
	public static final int MIN_STRENGTH = 25, MAX_STRENGTH = 200;

	/** Both are off by default: SwiftFrame alone must not change the picture. */
	public static volatile boolean blur, extra;
	public static volatile int strength = 100;
	public static boolean hand = true, blend;

	/** Frames the game really draws per second, and how often the monitor can show one. */
	public static volatile double fps = 60;
	public static volatile int refresh = 60;

	private static long lastFrame, lastRefreshCheck;
	private static double interval = 1 / 60.0;

	private Motion() {
	}

	private static Path file() {
		return FabricLoader.getInstance().getConfigDir().resolve("swiftframe-motion.properties");
	}

	public static void load() {
		Properties p = new Properties();
		if (Files.exists(file())) {
			try (var in = Files.newBufferedReader(file())) {
				p.load(in);
				strength = Math.clamp(Integer.parseInt(p.getProperty("strength", "100").trim()), MIN_STRENGTH, MAX_STRENGTH);
			} catch (IOException | IllegalArgumentException e) {
				SwiftFrame.LOG.warn("Could not read {}", file(), e);
			}
		}
		blur = Boolean.parseBoolean(p.getProperty("motion_blur", "false"));
		extra = Boolean.parseBoolean(p.getProperty("extra_frames", "false"));
		hand = Boolean.parseBoolean(p.getProperty("blur_held_item", "true"));
		blend = Boolean.parseBoolean(p.getProperty("blend_real_frames", "false"));
	}

	public static void save() {
		try {
			Files.writeString(file(), "# SwiftFrame motion settings, also in Mod Menu\nmotion_blur=" + blur + "\n# percent, " + MIN_STRENGTH + " to " + MAX_STRENGTH + "\nstrength=" + strength
				+ "\nblur_held_item=" + hand + "\nblend_real_frames=" + blend + "\nextra_frames=" + extra + "\n");
		} catch (IOException e) {
			SwiftFrame.LOG.warn("Could not write {}", file(), e);
		}
	}

	/**
	 * Half the length of the blur in seconds. The whole blur spans two shown frames with most weight in the middle, as in
	 * the reference recording. Below 60 shown frames it gets shorter, because aiming suffers more from a long blur than
	 * the eye does from the gap.
	 */
	public static double halfBlur(double shown) {
		return strength / 100.0 / shown * Math.clamp(0.2 + 0.8 * shown / 60, 0.4, 1);
	}

	/** Called once per game frame, before anything is drawn. */
	public static void startFrame() {
		long now = System.nanoTime();
		double seconds = (now - lastFrame - ExtraFrames.takeShowNanos()) / 1e9;
		lastFrame = now;
		if (seconds > 0 && seconds < 1) {
			interval += (seconds - interval) * Math.min(1, seconds * 6);
			fps = 1 / interval;
		}
		if (now - lastRefreshCheck > 1_000_000_000L) {
			lastRefreshCheck = now;
			int hz = Integer.getInteger("swiftframe.refresh", Game.refreshRate(Minecraft.getInstance()));
			refresh = hz > 0 ? hz : 60;
		}
		ExtraFrames.startFrame();
	}

	/** The world is drawn, the hand is not. */
	public static void worldDone(Vec3 position, float yaw, float pitch, Matrix4fc projection, Matrix4fc view) {
		if (ExtraFrames.showing()) {
			ExtraFrames.worldDone(yaw, pitch, projection, view);
		} else if (blur) {
			MotionBlur.worldDone(position, projection, view);
		}
	}

	/** This frame cannot be blurred or turned. */
	public static void skipWorld() {
		ExtraFrames.skipWorld();
	}

	/** World, hand and screen effects are drawn, the HUD is not. */
	public static void sceneDone(Matrix4fc handProjection) {
		try {
			if (ExtraFrames.showing()) {
				ExtraFrames.sceneDone();
			} else if (blur) {
				MotionBlur.sceneDone(handProjection);
			}
		} catch (IllegalStateException e) {
			SwiftFrame.LOG.error("Motion blur and extra frames are off until the game restarts", e);
			blur = extra = false;
		}
	}
}
