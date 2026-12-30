package dev.framewarp.mixin;

import dev.framewarp.LateMouse;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin {
	@Shadow
	private boolean mouseGrabbed;

	@Inject(method = "onMove", at = @At("HEAD"))
	private void framewarp$delivered(final long handle, final double x, final double y, final double dx, final double dy, final CallbackInfo ci) {
		LateMouse.delivered(dx, dy);
	}

	@Inject(method = "handleAccumulatedMovement", at = @At("TAIL"))
	private void framewarp$applied(final CallbackInfo ci) {
		LateMouse.applied(this.mouseGrabbed);
	}
}
