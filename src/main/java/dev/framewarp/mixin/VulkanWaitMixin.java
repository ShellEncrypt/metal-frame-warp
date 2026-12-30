package dev.framewarp.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.renderpearl.backend.vulkan.VulkanCommandEncoder;
import dev.framewarp.LateMouse;
import org.spongepowered.asm.mixin.Mixin;

/** The same for the game's own Vulkan renderer. */
@Mixin(VulkanCommandEncoder.class)
public abstract class VulkanWaitMixin {
	@WrapMethod(method = "awaitSubmitCompletion", require = 0)
	private boolean framewarp$sliceWait(final long submit, final long timeoutNs, final Operation<Boolean> original) {
		if (timeoutNs <= LateMouse.WAIT_SLICE_NS || !LateMouse.slicesWaits()) {
			return original.call(submit, timeoutNs);
		}
		long end = System.nanoTime() + timeoutNs;
		while (System.nanoTime() < end) {
			if (original.call(submit, LateMouse.WAIT_SLICE_NS)) {
				return true;
			}
			LateMouse.pump();
		}
		return false;
	}
}
