package dev.framewarp.harness;

import dev.framewarp.Config;
import dev.framewarp.GrabAccess;
import dev.framewarp.TestAngle;
import net.minecraft.client.*;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import org.lwjgl.sdl.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class HarnessMixin {
	@Unique private static int h$frame, h$step;
	@Unique private static boolean h$started;
	@Unique private static float h$yaw = 30F, h$pitch = 10F;
	@Unique private static final String[] NAMES = {"off", "zero", "yaw_true", "yaw_warp", "pitch_true", "pitch_warp", "both_true", "both_warp", "late_true", "late_warp", "late_warp1", "late_warp2", "late_warp3", "late_warp4", "late_warp5"};
	@Unique private static final float[][] CAM = {{0,0},{0,0},{6,0},{0,0},{0,6},{0,0},{5,-4},{0,0},{6,0},{0,0},{0,0},{0,0},{0,0},{0,0},{0,0}};
	@Unique private static final float[][] WARP = {{0,0},{0,0},{0,0},{6,0},{0,0},{0,6},{0,0},{5,-4},{0,0},{0,0},{0,0},{0,0},{0,0},{0,0},{0,0}};

	@Inject(method = "runTick", at = @At("HEAD"))
	private void h$tick(boolean advance, CallbackInfo ci) {
		Minecraft mc = (Minecraft)(Object)this;
		if (!h$started && mc.gui.screen() != null && mc.gui.overlay() == null) {
			h$started = true;
			try {
				Class<?> c = Class.forName("io.github.imcinq.puremetal.backend.MetalNative", false, Minecraft.class.getClassLoader());
				for (var m : c.getDeclaredMethods()) if (m.getName().contains("aitSubmit") || m.getName().contains("framewarp")) System.out.println("HARNESS metal " + m);
			} catch (Throwable t) { System.out.println("HARNESS metal class: " + t); }
			mc.options.tutorialStep = net.minecraft.client.tutorial.TutorialSteps.NONE;
			mc.options.pauseOnLostFocus = false;
			mc.createWorldOpenFlows().createFreshLevel("warp" + System.nanoTime(), MinecraftServer.DEMO_SETTINGS, WorldOptions.DEMO_OPTIONS, WorldPresets::createNormalWorldDimensions, new TitleScreen());
			return;
		}
		if (mc.player == null || mc.level == null) return;
		if (mc.gui.screen() != null) { mc.gui.setScreen(null); }
		((GrabAccess)(Object)mc.mouseHandler).h$grab();
		h$frame++;
		if (h$frame == 1) mc.player.getInventory().setItem(mc.player.getInventory().getSelectedSlot(), new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND_SWORD));
		int warm = Integer.getInteger("harness.warm", 400);
		if (h$frame < warm) { h$aim(mc, 0, 0); return; }
		int f = (h$frame - warm) % 12;
		if (h$step >= NAMES.length) { System.out.println("HARNESS DONE"); mc.stop(); return; }
		if (f == 0) {
			Config.enabled = h$step != 0;
			TestAngle.set(WARP[h$step][0], WARP[h$step][1]);
		}
		if (f == 11) {
			String name = NAMES[h$step];
			Screenshot.grab(mc.gameDirectory, name + ".png", mc.gameRenderer.mainRenderTarget(), 1, c -> System.out.println("HARNESS shot " + name));
			h$step++;
			return;
		}
		h$aim(mc, CAM[h$step][0], CAM[h$step][1]);
	}

	@Unique private static void h$aim(Minecraft mc, float dy, float dp) {
		mc.player.setYRot(h$yaw + dy); mc.player.yRotO = h$yaw + dy;
		mc.player.setXRot(h$pitch + dp); mc.player.xRotO = h$pitch + dp;
	}

	@Unique private static com.mojang.renderpearl.api.commands.GpuFence h$fence;
	@Inject(method = "renderFrame", at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/commands/CommandEncoder;submit()V"))
	private void h$fence(boolean advance, CallbackInfo ci) {
		if (h$fence != null) h$fence.close();
		h$fence = com.mojang.blaze3d.systems.RenderSystem.getDevice().createCommandEncoder().createFence();
	}

	/** The frame is already submitted; now the mouse moves by exactly 6 degrees. */
	@Inject(method = "renderFrame", at = @At(value = "INVOKE", shift = At.Shift.AFTER, target = "Lcom/mojang/renderpearl/api/commands/CommandEncoder;submit()V"))
	private void h$late(boolean advance, CallbackInfo ci) {
		Minecraft mc = (Minecraft)(Object)this;
		int warm = Integer.getInteger("harness.warm", 400);
		if (h$step >= 9 && h$step < NAMES.length && h$frame >= warm && (h$frame - warm) % 12 == 10) {
			boolean before = h$fence.awaitCompletion(0L);
			double s = mc.options.sensitivity().get() * 0.6F + 0.2F;
			try (SDL_Event e = SDL_Event.calloc()) {
				e.type(SDLEvents.SDL_EVENT_MOUSE_MOTION);
				e.motion().windowID(SDLVideo.SDL_GetWindowID(mc.getWindow().handle())).xrel((float)(6.0 / (s * s * s * 8 * 0.15)));
				SDLEvents.SDL_PushEvent(e);
			}
			System.out.println("HARNESS late " + NAMES[h$step] + ": GPU already finished before the event = " + before + ", just after = " + h$fence.awaitCompletion(0L));
		}
	}
}
