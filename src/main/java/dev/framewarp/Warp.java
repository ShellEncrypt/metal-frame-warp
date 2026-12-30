package dev.framewarp;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.ShaderSource;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.commands.RenderPassDescriptor;
import com.mojang.renderpearl.api.pipeline.*;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.mojang.blaze3d.pipeline.*;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/** Records the warp: hand mask after the hand is drawn, then latch + warp after the world and before the HUD. */
public final class Warp {
	private static final RenderPassLayout MASK_LAYOUT = RenderPassLayout.simple("Frame warp mask", GpuFormat.R8_UNORM);
	private static final RenderPassLayout LATCH_LAYOUT = RenderPassLayout.simple("Frame warp latch", GpuFormat.RGBA32_FLOAT);
	private static final RenderPassLayout COLOR_LAYOUT = RenderPassLayout.simple("Frame warp", GpuFormat.RGBA8_UNORM);

	private static final class Target {
		final GpuTexture texture;
		final GpuTextureView view;

		Target(final String name, final GpuFormat format, final int width, final int height) {
			int usage = GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_RENDER_ATTACHMENT;
			this.texture = RenderSystem.getDevice().createTexture(() -> name, usage, format, width, height, 1, 1);
			this.view = RenderSystem.getDevice().createTextureView(this.texture);
		}

		boolean fits(final int width, final int height) {
			return this.texture.getWidth(0) == width && this.texture.getHeight(0) == height;
		}

		void close() {
			this.view.close();
			this.texture.close();
		}
	}

	private static @Nullable CompiledRenderPipeline maskPipeline, latchPipeline, warpPipeline;
	private static @Nullable Target scene, mask, latch;
	private static boolean maskReady;
	private static boolean failed;

	private Warp() {
	}

	/** Only the plain first person view turns exactly with the mouse; anything else is left alone. */
	private static boolean wanted() {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer player = mc.player;
		return Config.enabled && !failed && player != null && mc.level != null && mc.gui.screen() == null && mc.gui.overlay() == null
			&& mc.mouseHandler.isMouseGrabbed() && mc.options.getCameraType().isFirstPerson() && !mc.options.smoothCamera
			&& mc.getCameraEntity() == player && !player.isSleeping();
	}

	/** Right after the hand is drawn, while the depth buffer holds only the hand. */
	public static void afterHand(final @Nullable GpuTextureView handDepth) {
		maskReady = false;
		if (!Config.holdHandStill || handDepth == null || !wanted()) {
			return;
		}
		try {
			compile();
			int w = handDepth.getWidth(0), h = handDepth.getHeight(0);
			if (mask == null || !mask.fits(w, h)) {
				if (mask != null) mask.close();
				mask = new Target("Frame warp hand mask", GpuFormat.R8_UNORM, w, h);
			}
			try (RenderPass pass = pass("Frame warp hand mask", MASK_LAYOUT, mask.view)) {
				pass.setPipeline(maskPipeline);
				pass.setUniform("HandDepth", handDepth, sampler(FilterMode.NEAREST));
				pass.draw(3, 1, 0, 0);
			}
			maskReady = true;
		} catch (RuntimeException e) {
			fail(e);
		}
	}

	/** The world is finished at full size in {@code main}; the HUD has not been drawn. */
	public static void beforeHud(final RenderTarget main, final CameraRenderState camera, final boolean worldDrawn) {
		GpuTexture color = main.getColorTexture();
		if (!worldDrawn || color == null || color.getFormat() != GpuFormat.RGBA8_UNORM || !wanted()) {
			LateMouse.idle();
			return;
		}
		try {
			compile();
			if (scene == null || !scene.fits(main.width, main.height)) {
				if (scene != null) scene.close();
				scene = new Target("Frame warp scene", GpuFormat.RGBA8_UNORM, main.width, main.height);
			}
			if (latch == null) {
				latch = new Target("Frame warp latch", GpuFormat.RGBA32_FLOAT, 1, 1);
			}
			if (mask == null) {
				mask = new Target("Frame warp hand mask", GpuFormat.R8_UNORM, 1, 1);
			}

			Minecraft mc = Minecraft.getInstance();
			Options options = mc.options;
			double s = options.sensitivity().get() * 0.6F + 0.2F;
			// Same formula as the game: cubed, times 8 unless looking through a spyglass, then 0.15 degrees per unit.
			double degrees = s * s * s * (mc.player.isScoping() ? 1.0 : 8.0) * 0.15;
			GpuBuffer angles = LateMouse.begin(
				1.0F / camera.projectionMatrix.m00(), 1.0F / Math.abs(camera.projectionMatrix.m11()), camera.xRot, maskReady,
				(float)(options.invertMouseX().get() ? -degrees : degrees), (float)(options.invertMouseY().get() ? -degrees : degrees)
			);

			CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
			encoder.copyTextureToTexture(color, scene.texture, 0, 0, 0, 0, 0, main.width, main.height);
			try (RenderPass pass = pass("Frame warp latch", LATCH_LAYOUT, latch.view)) {
				pass.setPipeline(latchPipeline);
				pass.setUniform("Warp", angles);
				pass.setUniform("Scene", scene.view, sampler(FilterMode.NEAREST));
				pass.draw(3, 1, 0, 0);
			}
			try (RenderPass pass = encoder.createRenderPass(() -> "Frame warp", COLOR_LAYOUT, main.getColorTextureView(), Optional.empty())) {
				pass.setPipeline(warpPipeline);
				pass.setUniform("Warp", angles);
				pass.setUniform("Scene", scene.view, sampler(FilterMode.LINEAR));
				pass.setUniform("HandMask", mask.view, sampler(FilterMode.LINEAR));
				pass.setUniform("Latched", latch.view, sampler(FilterMode.NEAREST));
				pass.draw(3, 1, 0, 0);
			}
		} catch (RuntimeException e) {
			fail(e);
		}
	}

	private static void fail(final RuntimeException e) {
		failed = true;
		LateMouse.idle();
		FrameWarpMod.LOG.error("Frame warp turned itself off after an error", e);
	}

	private static RenderPass pass(final String name, final RenderPassLayout layout, final GpuTextureView target) {
		RenderPassDescriptor.Builder builder = RenderPassDescriptor.builder(() -> name, layout);
		builder.withAttachmentDontLoad(target);
		return RenderSystem.getDevice().createCommandEncoder().createRenderPass(builder.build());
	}

	private static GpuSampler sampler(final FilterMode mode) {
		return RenderSystem.getSamplerCache().getClampToEdge(mode);
	}

	private static void compile() {
		if (warpPipeline != null) {
			return;
		}
		maskPipeline = pipeline("hand_mask", MASK_LAYOUT, 15, BindGroupLayout.builder()
			.withUniform("HandDepth", UniformType.COMBINED_IMAGE_SAMPLER).build());
		latchPipeline = pipeline("latch", LATCH_LAYOUT, 15, BindGroupLayout.builder()
			.withUniform("Warp", UniformType.UNIFORM_BUFFER).withUniform("Scene", UniformType.COMBINED_IMAGE_SAMPLER).build());
		// Alpha is left as it was: other mods may keep data there.
		warpPipeline = pipeline("warp", COLOR_LAYOUT, 7, BindGroupLayout.builder()
			.withUniform("Warp", UniformType.UNIFORM_BUFFER).withUniform("Scene", UniformType.COMBINED_IMAGE_SAMPLER)
			.withUniform("HandMask", UniformType.COMBINED_IMAGE_SAMPLER).withUniform("Latched", UniformType.COMBINED_IMAGE_SAMPLER).build());
		FrameWarpMod.LOG.info("Frame warp ready on {}", RenderSystem.getDevice().getDeviceInfo());
	}

	private static CompiledRenderPipeline pipeline(final String fragment, final RenderPassLayout layout, final int writeMask, final BindGroupLayout uniforms) {
		RenderPipeline pipeline = RenderPipeline.builder()
			.withLocation(id(fragment)).withVertexShader(id("fullscreen")).withFragmentShader(id(fragment))
			.withBindGroupLayout(uniforms).withPrimitiveTopology(PrimitiveTopology.TRIANGLES).withCull(false)
			.withColorTargetState(new ColorTargetState(Optional.empty(), writeMask)).build();
		CompiledRenderPipeline compiled = RenderSystem.getPipelineBuilder().compilePipeline(pipeline, layout.subpass(0), SOURCE).finishCompile();
		if (compiled == null) {
			throw new IllegalStateException("The " + fragment + " shader did not compile");
		}
		return compiled;
	}

	private static Identifier id(final String path) {
		return Identifier.fromNamespaceAndPath("metalframewarp", path);
	}

	/** Reads the shaders from the jar, so no resource pack or Fabric API is needed. */
	private static final ShaderSource SOURCE = new ShaderSource() {
		@Override
		public String getShader(final Identifier id, final ShaderType type) {
			String path = "/framewarp/" + id.getPath() + (type == ShaderType.VERTEX ? ".vsh" : ".fsh");
			try (InputStream in = Warp.class.getResourceAsStream(path)) {
				return in == null ? null : new String(in.readAllBytes(), StandardCharsets.UTF_8);
			} catch (IOException e) {
				return null;
			}
		}

		@Override
		public CachedIncludeSource getInclude(final Identifier id) {
			return null;
		}

		@Override
		public void close() {
		}
	};
}
