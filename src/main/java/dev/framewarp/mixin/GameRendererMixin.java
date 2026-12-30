package dev.framewarp.mixin;

import com.mojang.blaze3d.pipeline.RenderTarget;
import dev.framewarp.LateMouse;
import dev.framewarp.Warp;
import java.util.List;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.GameRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
	@Shadow
	@Final
	private RenderTarget mainRenderTarget;
	@Shadow
	@Final
	private RenderTarget hud3DTarget;
	@Shadow
	@Final
	private GameRenderState gameRenderState;
	@Shadow
	@Final
	private List<?> appliedPostEffects;

	@Inject(method = "render", at = @At("HEAD"))
	private void framewarp$frameStart(final CallbackInfo ci) {
		LateMouse.pump();
	}

	@Inject(method = "renderLevel", at = @At("TAIL"))
	private void framewarp$afterHand(final CallbackInfo ci) {
		// With a post effect active the game draws the hand's depth into its own target.
		Warp.afterHand((this.appliedPostEffects.isEmpty() ? this.mainRenderTarget : this.hud3DTarget).getDepthTextureView());
	}

	// After this call, so Pure Metal (which hooks right before it) has already upscaled the world to full size.
	@Inject(method = "render", at = @At(value = "INVOKE", shift = At.Shift.AFTER, target = "Lnet/minecraft/client/renderer/fog/FogRenderer;endFrame()V"))
	private void framewarp$beforeHud(final CallbackInfo ci) {
		Warp.beforeHud(this.mainRenderTarget, this.gameRenderState.levelRenderState.cameraRenderState, this.gameRenderState.shouldRenderLevel);
	}
}
