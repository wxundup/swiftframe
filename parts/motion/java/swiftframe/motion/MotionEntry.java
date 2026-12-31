package swiftframe.motion;

import net.fabricmc.api.ClientModInitializer;

public final class MotionEntry implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		Motion.load();
	}
}
