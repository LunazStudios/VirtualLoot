package com.lunazstudios.virtualloot.mixin;

import com.lunazstudios.virtualloot.integration.VirtualLootCompat;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;

public final class VirtualLootMixinPlugin implements IMixinConfigPlugin {
    private static final String COBBREEDING_PACKAGE = "com.lunazstudios.virtualloot.mixin.cobbreeding.";

    private static final String COBBLEWORKERS_PACKAGE = "com.lunazstudios.virtualloot.mixin.cobbleworkers.";

    @Override
    public void onLoad(String mixinPackage) {
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (mixinClassName.startsWith(COBBLEWORKERS_PACKAGE)) {
            return VirtualLootCompat.isCobbleworkersClassAvailable();
        }
        return !mixinClassName.startsWith(COBBREEDING_PACKAGE) || VirtualLootCompat.isCobbreedingClassAvailable();
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
    }

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }
}
