package dev.framewarp;

import java.util.List;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/** The Pure Metal hook only applies when Pure Metal is installed. */
public final class MixinPlugin implements IMixinConfigPlugin {
	@Override
	public boolean shouldApplyMixin(final String target, final String mixin) {
		return !mixin.endsWith("PureMetalWaitMixin") || FabricLoader.getInstance().isModLoaded("puremetal");
	}

	@Override public void onLoad(final String mixinPackage) { }
	@Override public String getRefMapperConfig() { return null; }
	@Override public void acceptTargets(final Set<String> mine, final Set<String> others) { }
	@Override public List<String> getMixins() { return null; }
	@Override public void preApply(final String target, final ClassNode node, final String mixin, final IMixinInfo info) { }
	@Override public void postApply(final String target, final ClassNode node, final String mixin, final IMixinInfo info) { }
}
