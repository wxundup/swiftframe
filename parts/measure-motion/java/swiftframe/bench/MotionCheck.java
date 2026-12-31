package swiftframe.bench;

import com.mojang.blaze3d.platform.NativeImage;
import swiftframe.SwiftFrame;
import swiftframe.Opt;
import swiftframe.menu.SettingsScreen;
import swiftframe.motion.Clock;
import swiftframe.motion.ExtraFrames;
import swiftframe.motion.Motion;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.system.MemoryUtil;

/**
 * -Dswiftframe.motion=all runs scripted turns with every setting, saves the pictures and measures how far they are behind
 * the mouse. The mouse is simulated on a thread of its own inside the game, the real one is disconnected meanwhile.
 */
public final class MotionCheck {
	private static final String PLAN = System.getProperty("swiftframe.motion", "");
	public static final boolean ACTIVE = !PLAN.isEmpty();
	private static final Path OUT = Path.of("swiftframe-motion");

	/** name, blur, blend, extra, FPS limit (260 is none), movement, pictures, seconds */
	private record Case(String name, boolean blur, boolean blend, boolean extra, int limit, String move, int pictures, double seconds) {
	}

	private static final List<Case> CASES = new ArrayList<>(List.of(
		new Case("still-off", false, false, false, 30, "still", 1, 1.5),
		new Case("still-off2", false, false, false, 30, "still", 1, 1.5),
		new Case("still-blur", true, false, false, 30, "still", 1, 2),
		new Case("still-extra", false, false, true, 30, "still", 1, 3),
		new Case("turn30-off", false, false, false, 30, "turn", 2, 3),
		new Case("turn30-blur", true, false, false, 30, "turn", 2, 3),
		new Case("turn60-blur", true, false, false, 60, "turn", 2, 3),
		new Case("turnmax-blur", true, false, false, 260, "turn", 2, 3),
		new Case("turnmax-blend", true, true, false, 260, "turn", 2, 3),
		new Case("turn30-extra", false, false, true, 30, "turn", 0, 4),
		new Case("turn30-extra-pictures", false, false, true, 30, "turn", 6, 4),
		new Case("turn30-extra-blur", true, false, true, 30, "turn", 3, 4),
		new Case("turn50-extra", false, false, true, 50, "turn", 0, 4),
		new Case("recover-extra", false, false, true, 260, "turn", 0, 5),
		new Case("load-off", false, false, false, 260, "turn", 0, 4),
		new Case("load-extra", false, false, true, 260, "turn", 0, 4),
		new Case("swing60-off", false, false, false, 60, "swing", 3, 3),
		new Case("swing60-blur", true, false, false, 60, "swing", 3, 3),
		new Case("pair-off", false, false, false, 60, "swing", 12, 14),
		new Case("pair-blur", true, false, false, 60, "swing", 12, 14),
		new Case("mob60-off", false, false, false, 60, "mob", 2, 4),
		new Case("mob60-blur", true, false, false, 60, "mob", 2, 4),
		new Case("truth-extra", false, false, true, 10, "drift", 1, 3),
		new Case("truth-real", false, false, false, 60, "truth", 1, 2),
		new Case("cost-off", false, false, false, 260, "turn", 0, 4),
		new Case("cost-blur", true, false, false, 260, "turn", 0, 4),
		new Case("cost-blend", true, true, false, 260, "turn", 0, 4),
		new Case("cost-off2", false, false, false, 260, "turn", 0, 4),
		new Case("menu", true, false, true, 260, "menu", 1, 2.5),
		new Case("menu-hover", true, false, true, 260, "menu", 1, 2.5),
		new Case("menu-off", false, false, false, 260, "menu", 1, 2.5),
		new Case("menu-big", true, false, true, 260, "menu", 1, 2.5),
		new Case("menu-small", true, false, true, 260, "menu", 1, 2.5)));

	private static final StringBuilder report = new StringBuilder();
	private static int index = -1, taken, frames;
	private static long joined, start, wait;
	private static boolean done;
	private static volatile String move = "still";
	private static volatile double sentX, sentY, speed;
	private static volatile float zeroYaw;
	private static volatile double zeroX;
	private static volatile float truthYaw;

	private record Seen(long time, float yaw, double mouseYaw) {
	}

	private static final List<Seen> seen = new ArrayList<>();
	private static final List<long[]> frameTimes = new ArrayList<>();
	private static int save;

	private MotionCheck() {
	}

	private static void cmd(String c) {
		var s = Minecraft.getInstance().getSingleplayerServer();
		s.execute(() -> s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(), c));
	}

	/** Where the game's thread spends its time under load, to find anything that makes it wait. */
	private static void sample(Thread game) {
		java.util.Map<String, Integer> where = new java.util.HashMap<>();
		int n = 0;
		while (!done) {
			if (index >= 0 && index < CASES.size() && CASES.get(index).name.equals("load-extra") && wait == 0 && System.nanoTime() - start > 1_500_000_000L) {
				StackTraceElement[] s = game.getStackTrace();
				StringBuilder b = new StringBuilder();
				for (int i = 0; i < Math.min(7, s.length); i++) {
					b.append(s[i].getClassName().replaceAll(".*\\.", "")).append('.').append(s[i].getMethodName()).append(" < ");
				}
				where.merge(b.toString(), 1, Integer::sum);
				n++;
			} else if (n > 0) {
				int all = n;
				where.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).limit(8).forEach(e -> report.append(String.format("  %4.1f%% %s%n", e.getValue() * 100.0 / all, e.getKey())));
				return;
			}
			try {
				Thread.sleep(1);
			} catch (InterruptedException e) {
				return;
			}
		}
	}

	private static void mouse() {
		long begin = System.nanoTime();
		double from = 0;
		String was = "";
		while (!done) {
			String m = move;
			if (!m.equals(was)) {
				was = m;
				begin = System.nanoTime();
				from = sentX;
			}
			double t = (System.nanoTime() - begin) / 1e9;
			// 0.15 degrees per pixel at the normal sensitivity: a swing of 50 degrees each way, up to 260 degrees a second.
			double to = switch (m) {
				case "turn" -> from + 333 * Math.sin(t * 5.2);
				case "drift" -> from + 200 * t;
				default -> from;
			};
			speed = m.equals("turn") ? Math.abs(Math.cos(t * 5.2)) : 1;
			if (to != sentX) {
				sentX = to;
				Rig.move(Minecraft.getInstance(), to, sentY);
			}
			try {
				Thread.sleep(1);
			} catch (InterruptedException e) {
				return;
			}
		}
	}

	/** Runs on the second thread, right before a picture is shown. */
	public static void shown(int width, int height, float yaw) {
		long now = System.nanoTime();
		synchronized (seen) {
			seen.add(new Seen(now, yaw, zeroYaw + (sentX - zeroX) * 0.15));
			if (save > 0 && seen.size() > 60 && speed > 0.95) {
				save--;
				Case c = CASES.get(index);
				truthYaw = yaw;
				ByteBuffer b = MemoryUtil.memAlloc(width * height * 4);
				GL11C.glReadPixels(0, 0, width, height, GL11C.GL_RGBA, GL11C.GL_UNSIGNED_BYTE, b);
				String name = c.name + "-" + (c.pictures - save) + ".png";
				Thread.startVirtualThread(() -> write(b, width, height, name));
				report.append("  picture ").append(name).append(" yaw ").append(yaw).append('\n');
			}
		}
	}

	private static void write(ByteBuffer b, int width, int height, String name) {
		BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
		for (int y = 0; y < height; y++) {
			for (int x = 0; x < width; x++) {
				int i = ((height - 1 - y) * width + x) * 4;
				image.setRGB(x, y, (b.get(i) & 255) << 16 | (b.get(i + 1) & 255) << 8 | b.get(i + 2) & 255);
			}
		}
		MemoryUtil.memFree(b);
		try {
			ImageIO.write(image, "png", new File(OUT.toFile(), name));
		} catch (Exception e) {
			SwiftFrame.LOG.error("No picture", e);
		}
	}

	public static void frame() {
		Minecraft mc = Minecraft.getInstance();
		long now = System.nanoTime();
		if (done || mc.level == null || mc.player == null) {
			return;
		}
		if (joined == 0) {
			joined = now;
			OUT.toFile().mkdirs();
			Rig.takeMouse(mc);
			Thread game = Thread.currentThread();
			Thread.ofPlatform().daemon().start(() -> sample(game));
			Thread t = new Thread(MotionCheck::mouse, "Simulated mouse");
			t.setDaemon(true);
			t.start();
			for (String c : new String[] {"gamerule advance_time false", "gamerule doDaylightCycle false", "gamerule doWeatherCycle false", "gamerule doMobSpawning false", "gamerule advance_weather false", "gamerule spawn_mobs false", "time set 6000", "weather clear", "gamemode creative @a", "clear @a",
				"kill @e[type=!player]", "item replace entity @a hotbar.0 with diamond_sword", "item replace entity @a weapon.offhand with shield", "item replace entity @a hotbar.1 with tnt_minecart 3"}) {
				cmd(c);
			}
			if (!PLAN.equals("all")) {
				CASES.removeIf(c -> !List.of(PLAN.split(",")).contains(c.name));
			}
			return;
		}
		Rig.firstSlot(mc);
		if (index < 0) {
			if (now - joined > (PLAN.contains("still") || PLAN.equals("all") ? 20e9 : 7e9)) {
				next(mc, now);
			}
			return;
		}
		Case c = CASES.get(index);
		if (wait != 0) {
			if (now > wait) {
				wait = 0;
				begin(mc, c, now);
			}
			return;
		}
		double t = (now - start) / 1e9;
		if (c.name.startsWith("load")) {
			// A slow processor: 14 ms more work in every frame.
			while (System.nanoTime() - now < 14_000_000L) {
				Thread.onSpinWait();
			}
		}
		if (c.move.equals("swing") && Rig.swinging(mc) == 0) {
			Rig.swing(mc);
		}
		if (c.move.equals("mob")) {
			cmd("tp @e[type=pig] " + pig(mc, 4 * Math.sin(t * 3)) + " -70 0");
		}
		if (t > 1.2) {
			synchronized (frameTimes) {
				frameTimes.add(new long[] {now, (long) (mc.player.getYRot() * 1000)});
			}
			if (c.pictures > taken && t > c.seconds * 0.6 && !ExtraFrames.running() && due(c, mc, t)) {
				String name = c.name + "-" + ++taken + ".png";
				if (c.name.startsWith("pair")) {
					report.append("  ").append(name).append(" at ").append(Rig.swing(mc, Clock.partialTick())).append(" of the swing\n");
				}
				Rig.picture(mc, img -> store(img, name));
			}
		}
		if (t > c.seconds) {
			finish(mc, c);
			next(mc, now);
		}
	}

	/** Six blocks ahead, at eye level so that no grass hides it, and this far to the side. */
	private static String pig(Minecraft mc, double side) {
		double yaw = Math.toRadians(20), x = mc.player.getX() - Math.sin(yaw) * 6 - Math.cos(yaw) * side, z = mc.player.getZ() + Math.cos(yaw) * 6 - Math.sin(yaw) * side;
		return String.format(Locale.ROOT, "%.3f %.3f %.3f", x, mc.player.getY() + 1, z);
	}

	/** The way a player gets there, when Mod Menu is installed. */
	private static Screen settings() {
		if (!FabricLoader.getInstance().isModLoaded("modmenu")) {
			return new SettingsScreen(null);
		}
		try {
			Screen s = (Screen) Class.forName("com.terraformersmc.modmenu.ModMenu").getMethod("getConfigScreen", String.class, Screen.class).invoke(null, "swiftframe", null);
			report.append("  Mod Menu opens ").append(s == null ? "nothing" : s.getClass().getName()).append('\n');
			return s;
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	/** Pictures are taken where the movement is fastest. */
	private static boolean due(Case c, Minecraft mc, double t) {
		return switch (c.move) {
			case "turn" -> Math.abs(Math.cos(t * 5.2)) > 0.95;
			// The same point of the swing in both, so that the two pictures can be laid side by side.
			case "swing" -> c.name.startsWith("pair") ? Math.abs(Rig.swing(mc, Clock.partialTick()) - 0.3F) < 0.03F : Rig.swinging(mc) > 0.05 && Rig.swinging(mc) < 0.7;
			case "mob" -> Math.abs(Math.cos(t * 3)) > 0.95;
			default -> true;
		};
	}

	private static void store(NativeImage img, String name) {
		try (img) {
			img.writeToFile(OUT.resolve(name));
		} catch (Exception e) {
			SwiftFrame.LOG.error("No picture", e);
		}
	}

	private static void next(Minecraft mc, long now) {
		if (++index >= CASES.size()) {
			done = true;
			try {
				Files.writeString(OUT.resolve("report.txt"), SwiftFrame.version() + ", " + Motion.refresh + " Hz, window " + mc.getWindow().getWidth() + "x" + mc.getWindow().getHeight() + "\n" + report);
				Files.copy(OUT.resolve("report.txt"), Path.of("swiftframe-smoke.txt"), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
			} catch (Exception e) {
				SwiftFrame.LOG.error("No report", e);
			}
			mc.stop();
			return;
		}
		Case c = CASES.get(index);
		Opt.available().forEach(o -> o.on = true);
		Motion.blur = c.blur;
		Motion.blend = c.blend;
		Motion.extra = c.extra;
		mc.options.framerateLimit().set(c.limit);
		move = "still";
		cmd("tp @e[type=pig] ~ -400 ~");
		cmd(c.move.equals("mob") || c.name.startsWith("pair") ? "tick unfreeze" : "tick freeze");
		if (c.move.equals("menu")) {
			mc.options.guiScale().set(c.name.equals("menu-big") ? 4 : c.name.equals("menu-small") ? 2 : 3);
			Rig.open(mc, settings());
		}
		// Whatever the simulated mouse still had on the way arrives before the view is set.
		wait = now + 200_000_000L;
	}

	private static void begin(Minecraft mc, Case c, long now) {
		mc.player.setYRot(c.move.equals("truth") ? truthYaw : 20);
		mc.player.setXRot(8);
		mc.player.yBob = mc.player.yBobO = mc.player.getYRot();
		mc.player.xBob = mc.player.xBobO = 8;
		zeroYaw = mc.player.getYRot();
		if (c.move.equals("mob")) {
			cmd("summon pig " + pig(mc, 0) + " {NoAI:1b,NoGravity:1b,Silent:1b,Invulnerable:1b}");
		}
		if (c.name.equals("menu-hover") || c.name.equals("menu-big")) {
			// The last row on the left, "Extra frames", has the longest explanation.
			var row = Rig.screen(mc).children().stream().filter(w -> w instanceof AbstractWidget a && a.getMessage().getString().startsWith("Extra")).map(w -> (AbstractWidget) w).findFirst().orElseThrow();
			int scale = (int) mc.getWindow().getGuiScale();
			Rig.move(mc, (row.getX() + 20) * scale, (row.getY() + 6) * scale);
		}
		zeroX = sentX;
		synchronized (seen) {
			seen.clear();
			save = c.extra && !c.move.equals("menu") ? c.pictures : 0;
		}
		frameTimes.clear();
		taken = 0;
		start = now;
		move = c.move;
	}

	private static void finish(Minecraft mc, Case c) {
		List<Seen> s;
		synchronized (seen) {
			s = new ArrayList<>(seen);
		}
		double span = (frameTimes.getLast()[0] - frameTimes.getFirst()[0]) / 1e9;
		report.append(String.format(Locale.ROOT, "%-22s drawn %7.1f FPS", c.name, (frameTimes.size() - 1) / span));
		if (s.size() > 80) {
			s = s.subList(60, s.size());
			long[] gaps = new long[s.size() - 1];
			double error = 0, behind = 0, speed = 0;
			for (int i = 1; i < s.size(); i++) {
				gaps[i - 1] = s.get(i).time - s.get(i - 1).time;
				double v = s.get(i).mouseYaw - s.get(i - 1).mouseYaw, off = s.get(i).mouseYaw - s.get(i).yaw;
				error += Math.abs(off);
				behind += off * Math.signum(v);
				speed += Math.abs(v);
			}
			Arrays.sort(gaps);
			double time = (s.getLast().time - s.getFirst().time) / 1e9;
			report.append(String.format(Locale.ROOT, ", shown %6.1f per second, gap median %.2f ms, 1%% worst %.2f ms, picture off by %.3f degrees, behind the mouse %.2f ms",
				gaps.length / time, gaps[gaps.length / 2] / 1e6, gaps[gaps.length * 99 / 100] / 1e6, error / gaps.length, behind / gaps.length / (speed / time) * 1000));
		} else if (s.size() > 0) {
			report.append(", only ").append(s.size()).append(" pictures shown");
		}
		report.append('\n');
		SwiftFrame.LOG.info("MOTION {}", report.substring(report.lastIndexOf("\n", report.length() - 2) + 1));
	}
}
