package dev.framewarp.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.framewarp.LateMouse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

/** While Pure Metal waits for the GPU, keep reading the mouse so the frame being drawn gets the newest angle. */
@Pseudo
@Mixin(targets = "io.github.imcinq.puremetal.backend.MetalNative", remap = false)
public abstract class PureMetalWaitMixin {
	@WrapMethod(method = "waitSubmit(JJJ)I", require = 0)
	private static int framewarp$sliceWait(final long device, final long submit, final long timeoutNs, final Operation<Integer> original) {
		if (timeoutNs <= LateMouse.WAIT_SLICE_NS || !LateMouse.slicesWaits()) {
			return original.call(device, submit, timeoutNs);
		}
		long end = System.nanoTime() + timeoutNs;
		while (System.nanoTime() < end) {
			int done = original.call(device, submit, LateMouse.WAIT_SLICE_NS);
			if (done != 0) {
				return done;
			}
			LateMouse.pump();
		}
		return 0;
	}
}
