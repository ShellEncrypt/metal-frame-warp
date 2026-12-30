package dev.framewarp;

import net.fabricmc.api.ClientModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class FrameWarpMod implements ClientModInitializer {
	public static final Logger LOG = LoggerFactory.getLogger("Metal Frame Warp");

	@Override
	public void onInitializeClient() {
		Config.load();
		LOG.info("Frame warp is {} (toggle key scancode {})", Config.enabled ? "on" : "off", Config.toggleScancode);
	}
}
