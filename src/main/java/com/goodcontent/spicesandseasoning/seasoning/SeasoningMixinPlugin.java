package com.goodcontent.spicesandseasoning.seasoning;

import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.*;
import java.util.*;

public final class SeasoningMixinPlugin implements IMixinConfigPlugin {
    @Override public void onLoad(String name) {}
    @Override public String getRefMapperConfig() { return null; }
    @Override public boolean shouldApplyMixin(String target,String mixin) {
        if (mixin.contains("Kaleidoscope")) {
            var mods = net.minecraftforge.fml.loading.FMLLoader.getLoadingModList();
            return mods != null && ServingOwnership.allowsKaleidoscope(mods.getModFileById(ServingOwnership.KC) != null,
                    mods.getModFileById(ServingOwnership.LEGACY) != null)
                    && getClass().getClassLoader().getResource("com/github/ysbbbbbb/kaleidoscopecookery/block/food/FoodBiteBlock.class") != null;
        }
        return true;
    }
    @Override public void acceptTargets(Set<String> own,Set<String> other) {}
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String n,ClassNode node,String m,IMixinInfo i) {}
    @Override public void postApply(String n,ClassNode node,String m,IMixinInfo i) {}
}
