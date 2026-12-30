package framelift;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import net.fabricmc.loader.api.FabricLoader;

/** One switch per optimization. All of them can be flipped while the game runs. */
public enum Opt {
	FLIP_PRESENT("Fast frame presentation", "Shows frames through a DXGI flip swapchain on its own thread instead of SwapBuffers. Windows only."),
	TERRAIN_INDIRECT("GPU terrain draw lists", "Keeps Sodium's terrain draw lists on the GPU and draws them with indirect calls."),
	SHARED_FENCES("Shared frame fence", "Uses one GPU fence per frame for all ring buffers instead of one per buffer."),
	STREAM_VERTICES("Streamed vertices", "Writes entity, item and effect vertices into a mapped ring buffer instead of a buffer the GPU is still reading.");

	public final String title, about;
	/** Read on the render thread many times per frame, so it is a plain field. */
	public boolean on = true;

	private static List<Opt> available;

	/** The switches that do something in this Minecraft version. The build writes the list. */
	public static List<Opt> available() {
		if (available == null) {
			try (var in = Opt.class.getResourceAsStream("/framelift.switches")) {
				String text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
				available = Arrays.stream(values()).filter(o -> text.contains(o.key())).toList();
			} catch (IOException e) {
				throw new IllegalStateException(e);
			}
		}
		return available;
	}

	Opt(String title, String about) {
		this.title = title;
		this.about = about;
	}

	public String key() {
		return this.name().toLowerCase(Locale.ROOT);
	}

	private static Path file() {
		return FabricLoader.getInstance().getConfigDir().resolve("framelift.properties");
	}

	public static void load() {
		Properties p = new Properties();
		if (Files.exists(file())) {
			try (var in = Files.newBufferedReader(file())) {
				p.load(in);
			} catch (IOException e) {
				Framelift.LOG.warn("Could not read {}", file(), e);
			}
		}
		for (Opt o : available()) {
			o.on = Boolean.parseBoolean(p.getProperty(o.key(), "true"));
		}
		save();
	}

	public static void save() {
		StringBuilder b = new StringBuilder("# Framelift: set a line to false to switch that optimization off\n");
		for (Opt o : available()) {
			b.append("# ").append(o.about).append('\n').append(o.key()).append('=').append(o.on).append('\n');
		}
		try {
			Files.writeString(file(), b);
		} catch (IOException e) {
			Framelift.LOG.warn("Could not write {}", file(), e);
		}
	}
}
