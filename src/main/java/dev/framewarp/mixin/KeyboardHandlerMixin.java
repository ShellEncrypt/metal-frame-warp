package dev.framewarp.mixin;

import dev.framewarp.Config;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardHandler.class)
public abstract class KeyboardHandlerMixin {
	@Shadow
	@Final
	private Minecraft minecraft;

	@Inject(method = "keyPress", at = @At("HEAD"))
	private void framewarp$toggle(final long handle, final int action, final KeyEvent event, final CallbackInfo ci) {
		if (action == 1 && event.key() == Config.toggleScancode && this.minecraft.player != null && this.minecraft.gui.screen() == null) {
			Config.enabled = !Config.enabled;
			Config.save();
			this.minecraft.gui.hud.setOverlayMessage(Component.literal("Frame Warp: " + (Config.enabled ? "ON" : "OFF")), false);
		}
	}
}
