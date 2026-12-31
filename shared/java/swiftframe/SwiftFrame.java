package swiftframe;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class SwiftFrame implements ClientModInitializer {
	public static final Logger LOG = LoggerFactory.getLogger("swiftframe");

	public static String version() {
		return "SwiftFrame " + FabricLoader.getInstance().getModContainer("swiftframe").orElseThrow().getMetadata().getVersion() + " on Minecraft " + FabricLoader.getInstance().getModContainer("minecraft").orElseThrow().getMetadata().getVersion();
	}

	@Override
	public void onInitializeClient() {
		Opt.load();
	}
}
