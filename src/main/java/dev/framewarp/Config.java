package dev.framewarp;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import net.fabricmc.loader.api.FabricLoader;

/** config/metal-frame-warp.properties */
public final class Config {
	public static volatile boolean enabled = true;
	public static volatile boolean holdHandStill = true;
	/** Largest correction in degrees; limits how far screen edges can stretch. */
	public static volatile float maxDegrees = 10.0F;
	/** SDL scancode; 64 is F7. */
	public static volatile int toggleScancode = 64;
	/** Logs once every five seconds how much turning was added after each frame was drawn. */
	public static volatile boolean logStats = false;

	private Config() {
	}

	private static Path file() {
		return FabricLoader.getInstance().getConfigDir().resolve("metal-frame-warp.properties");
	}

	public static void load() {
		Properties p = new Properties();
		if (Files.isRegularFile(file())) {
			try (Reader in = Files.newBufferedReader(file())) {
				p.load(in);
				enabled = Boolean.parseBoolean(p.getProperty("enabled", "true").trim());
				holdHandStill = Boolean.parseBoolean(p.getProperty("holdHandStill", "true").trim());
				logStats = Boolean.parseBoolean(p.getProperty("logStats", "false").trim());
				maxDegrees = Math.clamp(Float.parseFloat(p.getProperty("maxDegrees", "10").trim()), 0.5F, 25.0F);
				toggleScancode = Integer.parseInt(p.getProperty("toggleScancode", "64").trim());
			} catch (IOException | IllegalArgumentException e) {
				FrameWarpMod.LOG.warn("Could not read the config, using defaults for the rest", e);
			}
		}
		save();
	}

	public static void save() {
		Properties p = new Properties();
		p.setProperty("enabled", Boolean.toString(enabled));
		p.setProperty("holdHandStill", Boolean.toString(holdHandStill));
		p.setProperty("maxDegrees", Float.toString(maxDegrees));
		p.setProperty("toggleScancode", Integer.toString(toggleScancode));
		p.setProperty("logStats", Boolean.toString(logStats));
		try {
			Files.createDirectories(file().getParent());
			try (Writer out = Files.newBufferedWriter(file())) {
				p.store(out, "Metal Frame Warp");
			}
		} catch (IOException e) {
			FrameWarpMod.LOG.warn("Could not save the config", e);
		}
	}
}
