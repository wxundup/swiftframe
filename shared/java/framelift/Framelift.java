package framelift;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class Framelift implements ClientModInitializer {
	public static final Logger LOG = LoggerFactory.getLogger("framelift");

	public static String version() {
		return "Framelift " + FabricLoader.getInstance().getModContainer("framelift").orElseThrow().getMetadata().getVersion() + " on Minecraft " + FabricLoader.getInstance().getModContainer("minecraft").orElseThrow().getMetadata().getVersion();
	}

	@Override
	public void onInitializeClient() {
		Opt.load();
	}
}
