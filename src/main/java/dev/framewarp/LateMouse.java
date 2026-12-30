package dev.framewarp;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import java.nio.ByteBuffer;
import org.lwjgl.sdl.SDLEvents;
import org.lwjgl.sdl.SDL_EventFilter;
import org.lwjgl.sdl.SDL_MouseMotionEvent;
import org.lwjgl.system.MemoryUtil;

/**
 * Tracks mouse movement the game has not turned into camera movement yet, and writes it straight into the memory that
 * frames already handed to the GPU will read when they reach their warp pass.
 */
public final class LateMouse {
	private static final int EVENT_MOUSE_MOTION = 0x400;
	private static final int SLOTS = 4;
	private static final int SLOT_BYTES = 32;
	private static final long PUMP_INTERVAL_NS = 250_000L;
	/** How long each slice of a GPU wait lasts before the mouse is read again. */
	public static final long WAIT_SLICE_NS = 500_000L;
	/** Set only by the test harness: a fixed extra turn in degrees, as if the mouse had moved after the frame was drawn. */
	static volatile float testYaw, testPitch;

	/** One frame's uniform memory. It stays mapped so it can be written after the frame is submitted. */
	private static final class Slot {
		GpuBuffer buffer;
		GpuBufferSlice.MappedView view;
		ByteBuffer data;
		boolean live;
		double refX, refY;
		float yawPerCount, pitchPerCount;
		float pitchDeg;
		float lastYaw, lastPitch;
	}

	private static final Object LOCK = new Object();
	private static final Slot[] slots = new Slot[SLOTS];
	private static int next;
	private static SDL_EventFilter watch;

	/** Movement seen by SDL, delivered to the game, and applied to the camera. */
	private static double seenX, seenY, deliveredX, deliveredY, appliedX, appliedY;
	private static volatile boolean grabbed;
	private static volatile boolean working;
	private static long lastPump;

	private static long statStart;
	private static int statFrames, statPumps;
	private static double statTurn, statMax;

	private LateMouse() {
	}

	private static void install() {
		if (watch != null) {
			return;
		}
		// The device is ready by now, so the shared memory can be created together with the event watch.
		for (int i = 0; i < SLOTS; i++) {
			Slot slot = new Slot();
			slot.buffer = RenderSystem.getDevice().createBuffer(() -> "Frame warp angle", GpuBuffer.USAGE_MAP_WRITE | GpuBuffer.USAGE_UNIFORM, SLOT_BYTES);
			slot.view = slot.buffer.map(false, true);
			slot.data = slot.view.data();
			slots[i] = slot;
		}
		watch = SDL_EventFilter.create((userdata, event) -> {
			if (MemoryUtil.memGetInt(event) == EVENT_MOUSE_MOTION) {
				moved(SDL_MouseMotionEvent.nxrel(event), SDL_MouseMotionEvent.nyrel(event));
			}
			return true;
		});
		if (!SDLEvents.SDL_AddEventWatch(watch, 0L)) {
			throw new IllegalStateException("SDL refused the mouse watch");
		}
	}

	private static void moved(final float dx, final float dy) {
		synchronized (LOCK) {
			seenX += dx;
			seenY += dy;
			if (grabbed && working) {
				writeAll();
			}
		}
	}

	private static void writeAll() {
		for (Slot slot : slots) {
			if (slot != null && slot.live) {
				write(slot);
			}
		}
	}

	private static void write(final Slot slot) {
		float limit = Config.maxDegrees;
		float yaw = Math.clamp((float)((seenX - slot.refX) * slot.yawPerCount) + testYaw, -limit, limit);
		float pitch = Math.clamp((float)((seenY - slot.refY) * slot.pitchPerCount) + testPitch, -limit, limit);
		// The game stops the camera at straight up and straight down.
		pitch = Math.clamp(slot.pitchDeg + pitch, -90.0F, 90.0F) - slot.pitchDeg;
		slot.lastYaw = yaw;
		slot.lastPitch = pitch;
		slot.data.putFloat(16, (float)Math.toRadians(yaw));
		slot.data.putFloat(20, (float)Math.toRadians(pitch));
	}

	/** Starts a frame's warp and returns the memory its passes read. Degrees per count follow the game's own mouse math. */
	static GpuBuffer begin(final float tanX, final float tanY, final float pitchDeg, final boolean holdHand, final float yawPerCount, final float pitchPerCount) {
		install();
		pump();
		synchronized (LOCK) {
			Slot slot = slots[next];
			next = (next + 1) % SLOTS;
			stats(slot);
			slot.live = true;
			slot.refX = appliedX;
			slot.refY = appliedY;
			slot.yawPerCount = yawPerCount;
			slot.pitchPerCount = pitchPerCount;
			slot.pitchDeg = pitchDeg;
			slot.data.putFloat(0, tanX).putFloat(4, tanY).putFloat(8, (float)Math.toRadians(pitchDeg)).putFloat(12, holdHand ? 1.0F : 0.0F);
			slot.data.putFloat(24, 0.0F).putFloat(28, 0.0F);
			working = true;
			write(slot);
			return slot.buffer;
		}
	}

	/** No warp this frame: frames still on the GPU keep the last angle they were given. */
	static void idle() {
		if (working) {
			synchronized (LOCK) {
				working = false;
				for (Slot slot : slots) {
					if (slot != null) {
						slot.live = false;
					}
				}
			}
		}
	}

	private static void stats(final Slot finished) {
		if (!Config.logStats) {
			statStart = 0L;
			return;
		}
		long now = System.nanoTime();
		if (statStart == 0L) {
			statStart = now;
			statFrames = statPumps = 0;
			statTurn = statMax = 0.0;
		}
		if (finished.live) {
			double turn = Math.hypot(finished.lastYaw, finished.lastPitch);
			statFrames++;
			statTurn += turn;
			statMax = Math.max(statMax, turn);
		}
		double secs = (now - statStart) / 1e9;
		if (secs >= 5.0 && statFrames > 0) {
			FrameWarpMod.LOG.info(String.format(java.util.Locale.ROOT,
				"%.0f fps, mouse read %.0f times/s, late turn per frame: %.2f deg average, %.2f deg max",
				statFrames / secs, statPumps / secs, statTurn / statFrames, statMax));
			statStart = 0L;
		}
	}

	/** Collects new mouse movement now. Events stay queued, so the game still handles them normally on its next frame. */
	public static void pump() {
		if (!working || !RenderSystem.isOnRenderThread()) {
			return;
		}
		long now = System.nanoTime();
		if (now - lastPump >= PUMP_INTERVAL_NS) {
			lastPump = now;
			statPumps++;
			SDLEvents.SDL_PumpEvents();
		}
	}

	/** True while a GPU wait on this thread should be split up so the mouse keeps being read. */
	public static boolean slicesWaits() {
		return working && RenderSystem.isOnRenderThread();
	}

	public static void delivered(final double dx, final double dy) {
		synchronized (LOCK) {
			deliveredX += dx;
			deliveredY += dy;
		}
	}

	/** The event queue was just emptied, so everything seen was delivered; clears any drift from dropped events. */
	public static void queueEmptied() {
		synchronized (LOCK) {
			double driftX = deliveredX - seenX, driftY = deliveredY - seenY;
			if (driftX != 0.0 || driftY != 0.0) {
				deliveredX -= driftX;
				deliveredY -= driftY;
			}
		}
	}

	/** The game just turned the camera by everything delivered so far. */
	public static void applied(final boolean mouseGrabbed) {
		synchronized (LOCK) {
			appliedX = deliveredX;
			appliedY = deliveredY;
			grabbed = mouseGrabbed;
		}
	}
}
