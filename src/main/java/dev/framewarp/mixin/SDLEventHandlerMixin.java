package dev.framewarp.mixin;

import com.mojang.blaze3d.platform.SDLEventHandler;
import dev.framewarp.LateMouse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SDLEventHandler.class)
public abstract class SDLEventHandlerMixin {
	@Inject(method = "pollEvents", at = @At("TAIL"))
	private void framewarp$queueEmptied(final CallbackInfo ci) {
		LateMouse.queueEmptied();
	}
}
