package swiftframe.bench;

import swiftframe.SwiftFrame;
import swiftframe.Opt;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL30C;
import org.lwjgl.system.MemoryUtil;

/**
 * Short check that works in every game version: -Dswiftframe.smoke=5 waits for a world, runs five-second blocks with
 * everything off and on in turn, compares the pixels of neighbouring frames and closes the game. It also saves the last
 * frame of the last two blocks as swiftframe-off.png and swiftframe-on.png.
 */
public final class Smoke {
	private static final double SECONDS = Double.parseDouble(System.getProperty("swiftframe.smoke", "0"));
	public static final boolean ACTIVE = SECONDS > 0;
	private static final int BLOCKS = 6, PICTURES = 12;

	private static final StringBuilder report = new StringBuilder();
	private static final List<Double>[] fps = new List[] {new ArrayList<Double>(), new ArrayList<Double>()};
	private static final long[] times = new long[ACTIVE ? 2_000_000 : 0];
	private static final List<ByteBuffer> pictures = new ArrayList<>();
	private static int count, block = -1, shot = -1, saved;
	private static long joined, start, last;
	private static boolean done;

	private Smoke() {
	}

	/** Compares "off" with only these switches instead of all of them, for example terrain_indirect. */
	private static final String ONLY = System.getProperty("swiftframe.only", "");

	private static void all(boolean on) {
		for (Opt o : Opt.available()) {
			o.on = on && (ONLY.isEmpty() || ONLY.contains(o.key()));
		}
	}

	public static void picture(int framebuffer, int width, int height) {
		if (block >= BLOCKS - 2 && block < BLOCKS && last - start > (SECONDS + 0.4) * 1e9 && saved == block - BLOCKS + 2) {
			save(framebuffer, width, height, saved++ == 0 ? "swiftframe-off.png" : "swiftframe-on.png");
		}
		if (shot < 0 || shot >= PICTURES) {
			return;
		}
		pictures.add(read(framebuffer, width, height));
	}

	private static ByteBuffer read(int framebuffer, int width, int height) {
		ByteBuffer b = MemoryUtil.memAlloc(width * height * 4);
		int before = GL11C.glGetInteger(GL30C.GL_READ_FRAMEBUFFER_BINDING);
		GL30C.glBindFramebuffer(GL30C.GL_READ_FRAMEBUFFER, framebuffer);
		GL11C.glReadPixels(0, 0, width, height, GL11C.GL_RGBA, GL11C.GL_UNSIGNED_BYTE, b);
		GL30C.glBindFramebuffer(GL30C.GL_READ_FRAMEBUFFER, before);
		return b;
	}

	private static void save(int framebuffer, int width, int height, String name) {
		ByteBuffer b = read(framebuffer, width, height);
		BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
		for (int y = 0; y < height; y++) {
			for (int x = 0; x < width; x++) {
				int i = ((height - 1 - y) * width + x) * 4;
				image.setRGB(x, y, (b.get(i) & 255) << 16 | (b.get(i + 1) & 255) << 8 | b.get(i + 2) & 255);
			}
		}
		MemoryUtil.memFree(b);
		try {
			ImageIO.write(image, "png", new File(name));
		} catch (IOException e) {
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
			all(true);
		}
		if (block < 0) {
			if (now - joined > 10e9) {
				next(now);
			}
			return;
		}
		if (block < BLOCKS) {
			// Half a second for the switch to settle, and a tenth at the end for saving the picture.
			if (now - start > 5e8 && now - start < (SECONDS + 0.4) * 1e9 && count < times.length) {
				times[count++] = now - last;
			}
			last = now;
			if (now - start > (SECONDS + 0.5) * 1e9) {
				long[] t = Arrays.copyOf(times, count);
				Arrays.sort(t);
				double mean = Arrays.stream(t).average().orElse(1), worst = Arrays.stream(t, t.length - Math.max(1, t.length / 100), t.length).average().orElse(1);
				fps[block % 2].add(1e9 / mean);
				double swap = Frames.swapNanos / 1e6 / Math.max(1, Frames.swaps), gpu = Frames.gpuNanos / 1e6 / Math.max(1, Frames.gpuFrames);
				report.append(String.format(Locale.ROOT, "%-3s %8.1f fps  1%% low %7.1f | frame %.3f ms: rendering %.3f, showing it %.3f | GPU busy %.3f ms%n", block % 2 == 0 ? "off" : "on", 1e9 / mean, 1e9 / worst, mean / 1e6, mean / 1e6 - swap, swap, gpu));
				next(now);
			}
			return;
		}
		// Every other frame is drawn with everything on.
		if (++shot < PICTURES) {
			all(shot % 4 >= 2);
		} else {
			finish(mc);
		}
	}

	private static void next(long now) {
		block++;
		count = 0;
		Frames.reset();
		start = last = now;
		all(block % 2 == 1);
	}

	private static long differing(ByteBuffer a, ByteBuffer b) {
		long n = 0;
		for (int i = 0; i < a.capacity(); i += 4) {
			if ((a.getInt(i) ^ b.getInt(i)) << 8 != 0) {
				n++;
			}
		}
		return n;
	}

	private static void finish(Minecraft mc) {
		done = true;
		StringBuilder same = new StringBuilder(), cross = new StringBuilder();
		for (int i = 1; i < pictures.size(); i++) {
			boolean switched = (i % 4 >= 2) != ((i - 1) % 4 >= 2);
			(switched ? cross : same).append(' ').append(differing(pictures.get(i - 1), pictures.get(i)));
		}
		report.append("pixels that differ between neighbouring frames, same settings:").append(same).append("\n   switched off or on in between:").append(cross).append('\n');
		String head = String.format(Locale.ROOT, "%s | %dx%d | %s%n%s", SwiftFrame.version(), mc.getWindow().getWidth(), mc.getWindow().getHeight(), pictures.isEmpty() ? "not OpenGL" : GL11C.glGetString(GL11C.GL_RENDERER), Opt.available());
		double off = median(fps[0]), on = median(fps[1]);
		report.append(String.format(Locale.ROOT, "RESULT off %.1f fps, on %.1f fps, %.2fx%n", off, on, on / off));
		try {
			Files.writeString(Path.of("swiftframe-smoke.txt"), head + "\n" + report);
		} catch (IOException e) {
			SwiftFrame.LOG.error("No report", e);
		}
		mc.stop();
	}

	private static double median(List<Double> v) {
		double[] d = v.stream().mapToDouble(x -> x).sorted().toArray();
		return d.length == 0 ? 0 : d[d.length / 2];
	}
}
