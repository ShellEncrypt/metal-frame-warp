package dev.framewarp.harness;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.*;
@Mixin(MouseHandler.class)
public abstract class GrabMixin implements dev.framewarp.GrabAccess {
	@Shadow private boolean mouseGrabbed;
	@Override public void h$grab() { this.mouseGrabbed = true; }
}
