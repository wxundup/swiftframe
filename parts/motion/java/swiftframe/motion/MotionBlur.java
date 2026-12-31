package swiftframe.motion;

import swiftframe.motion.Passes.Input;
import swiftframe.motion.Passes.Pass;
import swiftframe.motion.Passes.Target;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;

/**
 * Blur on the game's own frames. Normally it is computed from how the camera, entities and the held item move, which
 * adds no delay. With "blend real frames" and enough of them, the last real frames are averaged instead.
 */
public final class MotionBlur {
	private static final int ENTITIES = 24, FRAMES = 8, HISTORY = 256;
	private static final Vec3 NONE = Vec3.ZERO;

	private static final class Moment {
		long time;
		final Matrix4f view = new Matrix4f();
		Vec3 position = NONE;
		final Matrix4f[] hand = {new Matrix4f(), new Matrix4f()};
		final Object[] item = new Object[2];
	}

	private static final Pass SPEED = new Pass("speed", "speed", -1, "Motion", 64 * 7 + 16 * 3 + 16 * 3 * ENTITIES, "WorldDepth", "HandDepth");
	private static final Pass TILES = new Pass("tiles", "tiles", 0, "Tiles", 16, "Speed");
	private static final Pass SPREAD = new Pass("spread", "tiles", 1, "Tiles", 16, "Speed");
	private static final Pass BLUR = new Pass("blur", "blur", -1, "Blur", 16, "Scene", "WorldDepth", "HandDepth", "Speed", "Fastest");
	private static final Pass BLEND = new Pass("blend", "blend", -1, "Weights", 32, "Frame0", "Frame1", "Frame2", "Frame3", "Frame4", "Frame5", "Frame6", "Frame7");

	private static final Moment[] history = new Moment[HISTORY];
	private static int moments;
	private static Moment now = new Moment();

	private static Target world, speed, tiles, fastest;
	private static final Target[] frames = new Target[FRAMES];
	private static final long[] frameTimes = new long[FRAMES];
	private static int nextFrame;
	private static boolean ready, blending;

	private MotionBlur() {
	}

	/** Remembers where the held item is drawn. */
	public static void hand(int side, ItemStack stack, Matrix4fc pose) {
		now.hand[side].set(pose);
		now.item[side] = stack.getItem();
	}

	static void worldDone(Vec3 position, Matrix4fc projection, Matrix4fc view) {
		Passes.begin();
		Target main = Passes.main();
		world = Passes.fit(world, "world", main.width, main.height, true);
		blending = Motion.blend && Motion.fps >= Motion.refresh * 2.0;
		if (!blending) {
			Passes.copyDepth(main, world);
		}
		Passes.end();
		now = history[moments % HISTORY] == null ? new Moment() : history[moments % HISTORY];
		history[moments % HISTORY] = now;
		moments++;
		now.time = System.nanoTime();
		now.position = position;
		now.item[0] = now.item[1] = null;
		// The renderer applies the view on top of the poses that hand() gets.
		drawn.set(projection).mul(view);
		turn.set(view);
		ready = true;
	}

	/** Projection and view of this frame. They go into the history only after the hand was drawn. */
	private static final Matrix4f drawn = new Matrix4f(), turn = new Matrix4f();

	static void sceneDone(Matrix4fc handProjection) {
		if (!ready) {
			return;
		}
		ready = false;
		now.view.set(drawn);
		for (int i = 0; i < 2; i++) {
			if (now.item[i] != null) {
				now.hand[i].mulLocal(turn);
			}
		}
		Target main = Passes.main();
		if (blending) {
			Passes.begin();
			blend(main);
			Passes.end();
			return;
		}
		double shown = Math.min(Motion.fps, Motion.refresh), half = Motion.halfBlur(shown);
		Moment before = before((long) (1e9 / shown));
		double span = before == null ? 0 : (now.time - before.time) / 1e9;
		// After a pause, a teleport or a new world there is nothing sensible to blur.
		if (span <= 0 || span > 0.25 || before.position.distanceToSqr(now.position) > 64) {
			return;
		}
		Passes.begin();
		blur(main, handProjection, before, span, half);
		Passes.end();
	}

	/** The newest moment that is at least this old, or the oldest one there is. */
	private static Moment before(long age) {
		Moment found = null;
		for (int i = moments - 2; i >= Math.max(0, moments - HISTORY); i--) {
			found = history[i % HISTORY];
			if (now.time - found.time >= age) {
				break;
			}
		}
		return found;
	}

	private record Box(Vec3 min, Vec3 max, Vec3 move, double distance) {
	}

	private static List<Box> moving(Vec3 camera, double span) {
		Minecraft mc = Minecraft.getInstance();
		List<Box> found = new ArrayList<>();
		float partial = Game.partialTick(mc);
		for (Entity e : mc.level.entitiesForRendering()) {
			double x = e.getX() - e.xo, y = e.getY() - e.yo, z = e.getZ() - e.zo, d = e.distanceToSqr(camera);
			if (d > 96 * 96 || x * x + y * y + z * z < 1e-5 || x * x + y * y + z * z > 64 || e == mc.player && mc.options.getCameraType().isFirstPerson()) {
				continue;
			}
			Vec3 at = e.getPosition(partial).subtract(camera);
			// Arms and held items reach out of the hitbox, the ground below must stay out of it.
			double r = e.getBbWidth() / 2 + 0.35;
			found.add(new Box(at.add(-r, 0.02, -r), at.add(r, e.getBbHeight() + 0.25, r), new Vec3(x, y, z).scale(span * 20), d));
		}
		found.sort((a, b) -> Double.compare(a.distance, b.distance));
		return found.size() > ENTITIES ? found.subList(0, ENTITIES) : found;
	}

	private static void vec(Values b, Vec3 v) {
		b.putVec4((float) v.x, (float) v.y, (float) v.z, 0);
	}

	private static void blur(Target main, Matrix4fc handProjection, Moment before, double span, double half) {
		int w = main.width, h = main.height, tile = Math.max(8, h / 12);
		speed = Passes.fit(speed, "speed", w, h, false);
		tiles = Passes.fit(tiles, "tiles", (w + tile - 1) / tile, (h + tile - 1) / tile, false);
		fastest = Passes.fit(fastest, "fastest", tiles.width, tiles.height, false);
		List<Box> boxes = moving(now.position, span);
		Vec3 camera = now.position.subtract(before.position);
		Matrix4f m = new Matrix4f();
		SPEED.run(speed, b -> {
			b.putMat4f(now.view.invert(m)).putMat4f(before.view).putMat4f(handProjection.invert(m));
			boolean[] on = new boolean[2];
			for (int i = 0; i < 2; i++) {
				on[i] = Motion.hand && now.item[i] != null && now.item[i] == before.item[i];
				b.putMat4f(on[i] ? now.hand[i].invert(m) : m.identity());
			}
			for (int i = 0; i < 2; i++) {
				b.putMat4f(on[i] ? m.set(handProjection).mul(before.hand[i]) : m.identity());
			}
			b.putVec4((float) camera.x, (float) camera.y, (float) camera.z, (float) (half / span)).putVec4(w, h, tile, boxes.size()).putVec4(on[0] ? 1 : 0, on[1] ? 1 : 0, 0, 0);
			for (int part = 0; part < 3; part++) {
				for (int i = 0; i < ENTITIES; i++) {
					vec(b, i >= boxes.size() ? NONE : part == 0 ? boxes.get(i).min : part == 1 ? boxes.get(i).max : boxes.get(i).move);
				}
			}
		}, new Input("WorldDepth", world, true), new Input("HandDepth", main, true));
		TILES.run(tiles, b -> b.putVec4(tile, 0, 0, 0), new Input("Speed", speed, false));
		SPREAD.run(fastest, b -> b.putVec4(tile, 0, 0, 0), new Input("Speed", tiles, false));
		Passes.copyColor(main, world);
		BLUR.run(main, b -> b.putVec4(w, h, tile, 0), new Input("Scene", world, false), new Input("WorldDepth", world, true),
			new Input("HandDepth", main, true), new Input("Speed", speed, false), new Input("Fastest", fastest, false));
	}

	/** The whole blur spans two refreshes, so its middle, and with it the picture, is one refresh old. */
	private static void blend(Target main) {
		double refresh = 1e9 / Motion.refresh * Motion.strength / 100;
		int last = (nextFrame + FRAMES - 1) % FRAMES;
		if (frames[last] == null || now.time - frameTimes[last] >= refresh / 3.2) {
			frames[nextFrame] = Passes.fit(frames[nextFrame], "frame " + nextFrame, main.width, main.height, false);
			Passes.copyColor(main, frames[nextFrame]);
			frameTimes[nextFrame] = now.time;
			nextFrame = (nextFrame + 1) % FRAMES;
		}
		float[] weights = new float[FRAMES];
		float total = 0;
		Input[] inputs = new Input[FRAMES];
		for (int i = 0; i < FRAMES; i++) {
			if (frames[i] == null || frames[i].width != main.width || frames[i].height != main.height) {
				return;
			}
			double age = (now.time - frameTimes[i]) / refresh;
			weights[i] = age >= 2 ? 0 : (float) (0.5 - 0.5 * Math.cos(Math.PI * age));
			total += weights[i];
			inputs[i] = new Input("Frame" + i, frames[i], false);
		}
		if (total <= 0.01) {
			return;
		}
		float t = total;
		BLEND.run(main, b -> b.putVec4(weights[0] / t, weights[1] / t, weights[2] / t, weights[3] / t).putVec4(weights[4] / t, weights[5] / t, weights[6] / t, weights[7] / t), inputs);
	}

	/** Forgets old frames, for example after the feature was off. */
	static void forget() {
		moments = 0;
		ready = false;
	}
}
