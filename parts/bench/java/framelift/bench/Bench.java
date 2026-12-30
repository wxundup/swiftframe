package framelift.bench;

import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.InactivityFpsLimit;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengl.GL11C;
import framelift.Opt;
import framelift.present.Frames;
import framelift.Framelift;

/**
 * Repeatable benchmark. It makes its own world from a fixed seed, stands in the same field at midnight and runs a
 * list of segments. A segment is scene:switches:seconds[:prof|:shot], for example field:off:8 or busy:all:6:prof.
 * Switches written as a|b flip between a and b every quarter second, so that background load hits both alike.
 */
public final class Bench {
	public static final String PLAN = System.getProperty("framelift.bench");
	/** What -Dframelift.bench=full runs, in about four minutes. */
	private static final String FULL = "warm:off:3;field:off:1:shot;field:all:1:shot;path:off:1:shot;path:all:1:shot;busy:off:1:shot;busy:all:1:shot;"
		+ "field:off:8;field:all:8;field:off:8;field:all:8;busy:off:6;busy:all:6;busy:off:6;busy:all:6;path:off:8;path:all:8;"
		+ "field:all-terrain_indirect|all:8;field:all-shared_fences|all:8;busy:all-stream_vertices|all:8;busy:all-terrain_indirect|all:8;busy:all-shared_fences|all:8;field:all-flip_present:6;field:all:6;"
		+ "field:off:5:noswap;field:all:5:noswap;field:off:5:prof;field:all:5:prof";
	public static final boolean UNATTENDED = PLAN != null;
	public static boolean active = UNATTENDED;
	public static PhaseProfiler profiler;

	private static final String WORLD = "framelift-bench";
	private static final long SEED = Long.getLong("framelift.seed", 4242L);
	private static final Path OUT = Path.of(System.getProperty("framelift.out", "framelift-bench"));
	private static final com.sun.management.ThreadMXBean THREADS = (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();

	private record Segment(String scene, String set, double seconds, String mode) {
	}

	private record Result(Segment seg, int frames, double avgFps, double low1, double low01, double medianMs, double allocKb, double cpuMs, int gcs) {
	}

	/** Paired comparison: neighbouring quarter-second blocks of the two settings are compared with each other. */
	private static final class Ab {
		final String[] sets;
		int side, frames, skip;
		long start, cpu, alloc;
		final List<double[]>[] blocks = new List[] {new ArrayList<double[]>(), new ArrayList<double[]>()};
		final long[][] all = {new long[2_000_000], new long[2_000_000]};
		final int[] n = new int[2];

		Ab(String set) {
			this.sets = set.split("\\|");
			apply(this.sets[0]);
			this.skip = 12;
		}

		void frame(long now, long dt) {
			if (this.skip > 0) {
				if (--this.skip == 0) {
					this.start = now;
					this.frames = 0;
					this.cpu = THREADS.getCurrentThreadCpuTime();
					this.alloc = THREADS.getCurrentThreadAllocatedBytes();
				}
				return;
			}
			this.frames++;
			if (this.n[this.side] < 2_000_000) {
				this.all[this.side][this.n[this.side]++] = dt;
			}
			if (now - this.start > BLOCK) {
				this.blocks[this.side].add(new double[] {(now - this.start) / 1e6 / this.frames, (THREADS.getCurrentThreadCpuTime() - this.cpu) / 1e6 / this.frames, (THREADS.getCurrentThreadAllocatedBytes() - this.alloc) / 1024.0 / this.frames});
				this.side ^= 1;
				apply(this.sets[this.side]);
				this.skip = 12;
			}
		}

		private double median(int side, int col) {
			return med(this.blocks[side].stream().mapToDouble(b -> b[col]).toArray());
		}

		String report(Segment s) {
			int pairs = Math.min(this.blocks[0].size(), this.blocks[1].size());
			double[] d = new double[pairs];
			for (int i = 0; i < pairs; i++) {
				d[i] = this.blocks[0].get(i)[0] - this.blocks[1].get(i)[0];
			}
			double mid = med(d);
			double[] dev = new double[pairs];
			for (int i = 0; i < pairs; i++) {
				dev[i] = Math.abs(d[i] - mid);
			}
			double err = 1.4826 * 1.2533 * med(dev) / Math.sqrt(pairs);
			StringBuilder b = new StringBuilder(String.format(Locale.ROOT, "%s [%s] A/B, %d pairs: B saves %.4f ms +- %.4f (%.1f%%)%n", s.scene, s.mode, pairs, mid, 2 * err, mid / this.median(0, 0) * 100));
			for (int i = 0; i < 2; i++) {
				long[] t = Arrays.copyOf(this.all[i], this.n[i]);
				Arrays.sort(t);
				b.append(String.format(Locale.ROOT, "   %s %-40s %7.1f fps  block median %.4f ms  frame median %.4f ms  1%% low %7.1f  0.1%% low %7.1f  thread cpu %.4f ms  alloc %.1f KB%n",
					i == 0 ? "A" : "B", this.sets[i], 1000 / this.median(i, 0), this.median(i, 0), t[t.length / 2] / 1e6, low(t, 0.01), low(t, 0.001), this.median(i, 1), this.median(i, 2)));
			}
			return b.toString();
		}
	}

	private static double med(double[] v) {
		if (v.length == 0) {
			return Double.NaN;
		}
		double[] d = v.clone();
		Arrays.sort(d);
		return d.length % 2 == 1 ? d[d.length / 2] : (d[d.length / 2 - 1] + d[d.length / 2]) / 2;
	}

	private enum State {
		BOOT, JOINING, SETUP, SETTLE, RUN, ENDING, DONE
	}

	private static State state = State.BOOT;
	private static long stateStart = System.nanoTime();
	private static final List<Segment> plan = new ArrayList<>();
	private static final List<Result> results = new ArrayList<>();
	private static final StringBuilder report = new StringBuilder();
	private static final Map<String, NativeImage> shots = new LinkedHashMap<>();
	private static int index = -1;
	private static String scene = "";
	private static long[] times = new long[UNATTENDED ? 4_000_000 : 0];
	private static int count;
	private static final long BLOCK = 250_000_000L;
	private static Ab ab;
	private static long last, runStart, allocStart, cpuStart;
	private static int gcStart;
	private static double x, y, z;
	private static int settleFrames;
	private static volatile boolean placed;
	private static Process smi;
	private static String stamp;

	private Bench() {
	}

	private static void go(State s) {
		state = s;
		stateStart = System.nanoTime();
		settleFrames = 0;
	}

	private static double elapsed() {
		return (System.nanoTime() - stateStart) / 1e9;
	}

	private static void parse(String text) {
		for (String part : text.split("[;,\\s]+")) {
			if (!part.isBlank()) {
				String[] f = part.split(":");
				plan.add(new Segment(f[0], f[1], Double.parseDouble(f[2]), f.length > 3 ? f[3] : ""));
			}
		}
	}

	/** "off", "all", "a+b" for only those, "all-a-b" for everything else. */
	private static void apply(String set) {
		boolean minus = set.startsWith("all");
		for (Opt o : Opt.available()) {
			o.on = minus;
		}
		if (set.equals("off") || set.equals("all")) {
			return;
		}
		for (String name : (minus ? set.substring(3) : set).split(minus ? "-" : "\\+")) {
			if (!name.isEmpty()) {
				Opt.valueOf(name.toUpperCase(Locale.ROOT)).on = !minus;
			}
		}
	}

	private static void cmd(IntegratedServer s, String c) {
		s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(), c);
	}

	public static void frame() {
		Minecraft mc = Minecraft.getInstance();
		long now = System.nanoTime();
		if (state == State.RUN) {
			if (count > 0 || last != 0) {
				if (count < times.length) {
					times[count++] = now - last;
				}
				if (ab != null) {
					ab.frame(now, now - last);
				}
			}
			last = now;
			if (profiler != null) {
				profiler.frame();
			}
			move(mc, plan.get(index).mode.equals("shot") ? 1.7 : (now - runStart) / 1e9);
			if (now - runStart > plan.get(index).seconds * 1e9) {
				finish(mc);
			}
			return;
		}
		try {
			step(mc);
		} catch (Exception e) {
			Framelift.LOG.error("Benchmark failed", e);
			go(State.DONE);
			mc.stop();
		}
	}

	private static void step(Minecraft mc) throws Exception {
		switch (state) {
			case BOOT -> {
				if (mc.getOverlay() == null && mc.screen instanceof TitleScreen) {
					parse(PLAN.equals("full") ? FULL : PLAN);
					window(mc);
					stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"));
					Files.createDirectories(OUT);
					options(mc);
					if (mc.getLevelSource().levelExists(WORLD)) {
						mc.createWorldOpenFlows().openWorld(WORLD, () -> Framelift.LOG.error("World would not open"));
					} else {
						LevelSettings ls = new LevelSettings(WORLD, GameType.SURVIVAL, new LevelSettings.DifficultySettings(Difficulty.PEACEFUL, false, false), true, WorldDataConfiguration.DEFAULT);
						mc.createWorldOpenFlows().createFreshLevel(WORLD, ls, new WorldOptions(SEED, false, false), WorldPresets::createNormalWorldDimensions, mc.screen);
					}
					go(State.JOINING);
				}
			}
			case JOINING -> {
				if (mc.level != null && mc.player != null && mc.screen == null && elapsed() > 2) {
					place(mc);
					go(State.SETUP);
				}
			}
			case SETUP -> {
				if (placed && elapsed() > 5) {
					header(mc);
					next(mc);
				}
			}
			case SETTLE -> {
				settleFrames++;
				move(mc, plan.get(index).mode.equals("shot") ? 1.7 : 0);
				boolean first = index == 0;
				if (elapsed() > (first ? 12 : scene.equals("rain") ? 8 : 1.2) && (mc.levelRenderer.hasRenderedAllSections() || elapsed() > 25)) {
					start();
				}
			}
			case ENDING -> {
				if (elapsed() > 1.5) {
					end(mc);
				}
			}
			default -> {
			}
		}
	}

	/** The window stays in front, because Windows shows a covered window more cheaply and that would flatter the result. */
	private static void window(Minecraft mc) {
		long w = mc.getWindow().handle();
		String at = System.getProperty("framelift.pos", PLAN.equals("full") ? "0,0" : null);
		if (at != null) {
			String[] xy = at.split(",");
			GLFW.glfwSetWindowPos(w, Integer.parseInt(xy[0]), Integer.parseInt(xy[1]));
			GLFW.glfwSetWindowAttrib(w, GLFW.GLFW_FLOATING, GLFW.GLFW_TRUE);
		}
		if (PLAN.equals("full")) {
			var mode = GLFW.glfwGetVideoMode(GLFW.glfwGetPrimaryMonitor());
			GLFW.glfwSetWindowSize(w, mode.width(), mode.height());
		}
	}

	private static void options(Minecraft mc) {
		var o = mc.options;
		o.pauseOnLostFocus = false;
		o.onboardAccessibility = false;
		o.enableVsync().set(false);
		o.framerateLimit().set(260);
		o.renderDistance().set(Integer.getInteger("framelift.rd", 10));
		o.simulationDistance().set(12);
		o.inactivityFpsLimit().set(InactivityFpsLimit.MINIMIZED);
		o.tutorialStep = net.minecraft.client.tutorial.TutorialSteps.NONE;
		for (var src : net.minecraft.sounds.SoundSource.values()) {
			o.getSoundSourceOptionInstance(src).set(0.0);
		}
	}

	/** Finds the nearest plains to spawn, which is the same place every time for a fixed seed. */
	private static void place(Minecraft mc) {
		IntegratedServer s = mc.getSingleplayerServer();
		s.execute(() -> {
			for (String rule : new String[] {"advance_time false", "advance_weather false", "spawn_mobs false", "random_tick_speed 0", "command_block_output false"}) {
				cmd(s, "gamerule " + rule);
			}
			cmd(s, "time set 18000");
			cmd(s, "weather clear 1000000");
			cmd(s, "kill @e[type=!player]");
			// Once more for what they dropped.
			cmd(s, "kill @e[type=!player]");
			ServerLevel l = s.overworld();
			var found = l.findClosestBiome3d(h -> h.is(Biomes.PLAINS), new BlockPos(0, 64, 0), 6400, 32, 64);
			BlockPos p = found == null ? new BlockPos(0, 64, 0) : found.getFirst();
			l.getChunk(p);
			int h = l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.getX(), p.getZ());
			x = p.getX() + 0.5;
			y = h;
			z = p.getZ() + 0.5;
			cmd(s, String.format(Locale.ROOT, "tp @a %.1f %d %.1f 0 8", x, h, z));
			cmd(s, "clear @a");
			int slot = 0;
			for (String it : new String[] {"diamond_sword", "diamond_pickaxe", "bow", "cooked_beef 32", "torch 64", "oak_planks 64", "shield", "water_bucket", "ender_pearl 12"}) {
				String[] f = it.split(" ");
				cmd(s, "item replace entity @a hotbar." + slot++ + " with " + f[0] + (f.length > 1 ? " " + f[1] : ""));
			}
			placed = true;
		});
	}

	private static void scene(Minecraft mc, String name) {
		if (name.equals(scene)) {
			return;
		}
		scene = name;
		IntegratedServer s = mc.getSingleplayerServer();
		s.execute(() -> {
			cmd(s, "tick unfreeze");
			cmd(s, name.equals("rain") ? "weather rain 1000000" : "weather clear 1000000");
			cmd(s, "kill @e[type=!player]");
			// Once more for what they dropped.
			cmd(s, "kill @e[type=!player]");
			cmd(s, String.format(Locale.ROOT, "tp @a %.1f %d %.1f 0 8", x, (int) y, z));
			if (name.startsWith("busy")) {
				String[] mobs = {"cow", "sheep", "pig", "chicken", "zombie", "skeleton", "creeper", "villager"};
				for (int i = 0; i < 64; i++) {
					int dx = i % 8 * 2 - 7, dz = i / 8 * 2 + 5;
					cmd(s, String.format(Locale.ROOT, "execute positioned %.1f 0 %.1f positioned over motion_blocking_no_leaves run summon %s ~ ~ ~ {NoAI:1b,Silent:1b,Invulnerable:1b,PersistenceRequired:1b,Rotation:[180f,0f]}", x + dx, z + dz, mobs[i % 8]));
				}
				for (int i = 0; i < 24; i++) {
					cmd(s, String.format(Locale.ROOT, "execute positioned %.1f 0 %.1f positioned over motion_blocking_no_leaves run summon item ~ ~ ~ {Item:{id:\"minecraft:diamond\",count:%d},Age:-32768,PickupDelay:32767}", x + i % 8 - 4, z + 3 + i / 8, i + 1));
				}
			}
		});
	}

	private static void move(Minecraft mc, double t) {
		if (mc.player == null) {
			return;
		}
		mc.player.getInventory().setSelectedSlot(0);
		float yaw = 0, pitch = 8;
		if (scene.equals("path")) {
			yaw = (float) (t * 45 % 360);
			pitch = (float) (8 + 14 * Math.sin(t * 0.9));
		}
		mc.player.setYRot(yaw);
		mc.player.setXRot(pitch);
		mc.player.yRotO = yaw;
		mc.player.xRotO = pitch;
		mc.player.setYHeadRot(yaw);
		mc.player.yHeadRotO = yaw;
		mc.player.yBob = mc.player.yBobO = yaw;
		mc.player.xBob = mc.player.xBobO = pitch;
	}

	private static void next(Minecraft mc) {
		if (++index >= plan.size()) {
			// Pictures arrive a few frames late.
			go(State.ENDING);
			return;
		}
		Segment s = plan.get(index);
		ab = null;
		apply(s.set.split("\\|")[0]);
		Frames.noSwap = s.mode.contains("noswap");
		scene(mc, s.scene);
		IntegratedServer srv = mc.getSingleplayerServer();
		srv.execute(() -> cmd(srv, s.mode.equals("shot") ? "tick freeze" : "tick unfreeze"));
		go(State.SETTLE);
	}

	private static int gcs() {
		int n = 0;
		for (GarbageCollectorMXBean b : ManagementFactory.getGarbageCollectorMXBeans()) {
			n += (int) Math.max(0, b.getCollectionCount());
		}
		return n;
	}

	private static void start() {
		Segment s = plan.get(index);
		count = 0;
		last = 0;
		if (s.mode.contains("prof")) {
			profiler = new PhaseProfiler(!s.mode.contains("profcpu"));
		}
		if (s.set.contains("|")) {
			ab = new Ab(s.set);
		}
		go(State.RUN);
		gcStart = gcs();
		allocStart = THREADS.getCurrentThreadAllocatedBytes();
		cpuStart = THREADS.getCurrentThreadCpuTime();
		runStart = System.nanoTime();
	}

	private static void finish(Minecraft mc) {
		Segment s = plan.get(index);
		double alloc = (THREADS.getCurrentThreadAllocatedBytes() - allocStart) / 1024.0 / Math.max(1, count);
		double cpu = (THREADS.getCurrentThreadCpuTime() - cpuStart) / 1e6 / Math.max(1, count);
		if (s.mode.equals("shot")) {
			Screenshot.takeScreenshot(mc.getMainRenderTarget(), img -> save(img, s));
		} else if (ab != null) {
			String r = ab.report(s);
			report.append(r);
			Framelift.LOG.info("BENCH {}", r);
		} else if (!s.scene.equals("warm")) {
			long[] t = Arrays.copyOf(times, count);
			long sum = 0;
			for (long v : t) {
				sum += v;
			}
			Arrays.sort(t);
			Result r = new Result(s, count, count / (sum / 1e9), low(t, 0.01), low(t, 0.001), t[t.length / 2] / 1e6, alloc, cpu, gcs() - gcStart);
			if (profiler == null) {
				results.add(r);
			}
			String line = String.format(Locale.ROOT, "%-6s %-34s %8.1f fps  1%% low %7.1f  0.1%% low %7.1f  median %.3f ms  alloc %.1f KB/frame  thread cpu %.3f ms  gc %d", s.scene, s.set + (s.mode.isEmpty() ? "" : " [" + s.mode + "]"), r.avgFps, r.low1, r.low01, r.medianMs, r.allocKb, r.cpuMs, r.gcs);
			report.append(line).append('\n');
			Framelift.LOG.info("BENCH {}", line);
		}
		if (profiler != null) {
			String p = profiler.report();
			report.append(p).append('\n');
			Framelift.LOG.info("BENCH phases\n{}", p);
			profiler.free();
			profiler = null;
		}
		next(mc);
	}

	/** Average FPS over the slowest share of frames, the way the usual overlays define it. */
	private static double low(long[] sorted, double share) {
		int n = Math.max(1, (int) (sorted.length * share));
		long sum = 0;
		for (int i = sorted.length - n; i < sorted.length; i++) {
			sum += sorted[i];
		}
		return n / (sum / 1e9);
	}

	private static void save(NativeImage img, Segment s) {
		String name = stamp + "-" + s.scene + "-" + s.set.replace('|', '_') + ".png";
		try {
			img.writeToFile(OUT.resolve(name));
		} catch (IOException e) {
			Framelift.LOG.error("Could not save {}", name, e);
		}
		NativeImage base = shots.putIfAbsent(s.scene, img);
		if (base != null) {
			long diff = 0;
			int max = 0;
			for (int py = 0; py < img.getHeight(); py++) {
				for (int px = 0; px < img.getWidth(); px++) {
					int a = base.getPixel(px, py), b = img.getPixel(px, py);
					if (a != b) {
						diff++;
						for (int sh = 0; sh < 24; sh += 8) {
							max = Math.max(max, Math.abs((a >> sh & 255) - (b >> sh & 255)));
						}
					}
				}
			}
			String line = String.format(Locale.ROOT, "picture %s: %s against the first shot: %d of %d pixels differ, largest step %d/255", s.scene, s.set, diff, (long) img.getWidth() * img.getHeight(), max);
			report.append(line).append('\n');
			Framelift.LOG.info("BENCH {}", line);
			img.close();
		}
	}

	private static void header(Minecraft mc) {
		report.append("Framelift benchmark ").append(stamp).append('\n');
		report.append("GPU: ").append(GL11C.glGetString(GL11C.GL_RENDERER)).append(" | ").append(GL11C.glGetString(GL11C.GL_VERSION)).append('\n');
		report.append("CPU: ").append(System.getenv("PROCESSOR_IDENTIFIER")).append(", ").append(Runtime.getRuntime().availableProcessors()).append(" threads\n");
		report.append("Java: ").append(System.getProperty("java.vm.version")).append("  args: ").append(ManagementFactory.getRuntimeMXBean().getInputArguments().stream().filter(a -> a.startsWith("-X")).toList()).append('\n');
		report.append("Window: ").append(mc.getWindow().getWidth()).append('x').append(mc.getWindow().getHeight()).append(" fullscreen=").append(mc.getWindow().isFullscreen()).append(" fabulous=").append(mc.options.improvedTransparency().get()).append(" view=").append(mc.options.renderDistance().get()).append('\n');
		report.append("Position: ").append(String.format(Locale.ROOT, "%.1f %.0f %.1f", x, y, z)).append('\n');
		report.append("Mods: ");
		FabricLoader.getInstance().getAllMods().stream().filter(m -> m.getContainingMod().isEmpty()).forEach(m -> report.append(m.getMetadata().getId()).append(' ').append(m.getMetadata().getVersion().getFriendlyString()).append(", "));
		report.append("\nParsec running: ").append(ProcessHandle.allProcesses().anyMatch(p -> p.info().command().orElse("").toLowerCase(Locale.ROOT).contains("parsec"))).append("\n\n");
		try {
			smi = new ProcessBuilder("nvidia-smi", "--query-gpu=timestamp,pstate,clocks.gr,clocks.mem,power.draw,utilization.gpu,temperature.gpu,clocks_throttle_reasons.active", "--format=csv", "-lms", "1000")
				.redirectErrorStream(true).redirectOutput(OUT.resolve(stamp + "-gpu.csv").toFile()).start();
		} catch (IOException e) {
			report.append("nvidia-smi not available\n");
		}
	}

	private static void end(Minecraft mc) {
		go(State.DONE);
		active = false;
		if (smi != null) {
			smi.destroy();
		}
		Map<String, List<Result>> by = new LinkedHashMap<>();
		for (Result r : results) {
			by.computeIfAbsent(r.seg.scene + " | " + r.seg.set + " " + r.seg.mode, k -> new ArrayList<>()).add(r);
		}
		report.append("\nMedian of repeats\n");
		by.forEach((k, v) -> report.append(String.format(Locale.ROOT, "%-44s n=%d  avg %8.1f fps (%.3f ms)  1%% low %7.1f  0.1%% low %7.1f  spread %.1f%%%n", k, v.size(), med(v, 0), 1000 / med(v, 0), med(v, 1), med(v, 2), spread(v))));
		report.append('\n');
		gpu();
		Path f = OUT.resolve(stamp + ".txt");
		try {
			Files.writeString(f, report);
		} catch (IOException e) {
			Framelift.LOG.error("Could not write {}", f, e);
		}
		Framelift.LOG.info("BENCH DONE {}\n{}", f.toAbsolutePath(), report);
		mc.stop();
	}

	/** Clocks, power and throttling, which decide a lot on a laptop. */
	private static void gpu() {
		try {
			List<String[]> rows = Files.readAllLines(OUT.resolve(stamp + "-gpu.csv")).stream().skip(1).map(l -> l.split(", ")).filter(f -> f.length == 8).toList();
			report.append("GPU while running (nvidia-smi, once a second)\n");
			String[] names = {"clock MHz", "memory MHz", "power W", "use %", "temperature C"};
			for (int i = 0; i < names.length; i++) {
				int c = i + 2;
				double[] v = rows.stream().map(f -> f[c].replaceAll("[^0-9.]", "")).filter(t -> !t.isEmpty()).mapToDouble(Double::parseDouble).toArray();
				report.append(String.format(Locale.ROOT, "  %-14s median %7.1f  lowest %7.1f  highest %7.1f%n", names[i], med(v), Arrays.stream(v).min().orElse(0), Arrays.stream(v).max().orElse(0)));
			}
			Map<String, Integer> why = new LinkedHashMap<>();
			rows.forEach(f -> why.merge(f[7], 1, Integer::sum));
			report.append("  clock limit reasons (0x4 power cap, 0x20 or 0x40 heat, 0x80 power brake): ").append(why).append('\n');
		} catch (IOException | RuntimeException e) {
			report.append("No GPU log: ").append(e).append('\n');
		}
	}

	private static double med(List<Result> v, int what) {
		return med(v.stream().mapToDouble(r -> what == 0 ? r.avgFps : what == 1 ? r.low1 : r.low01).toArray());
	}

	private static double spread(List<Result> v) {
		double[] d = v.stream().mapToDouble(Result::avgFps).sorted().toArray();
		return (d[d.length - 1] - d[0]) / med(v, 0) * 100;
	}
}
