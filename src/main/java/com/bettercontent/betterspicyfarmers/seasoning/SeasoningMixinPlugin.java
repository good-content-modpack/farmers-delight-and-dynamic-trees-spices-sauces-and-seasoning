package com.bettercontent.betterspicyfarmers.seasoning;

import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.*;
import java.util.*;

public final class SeasoningMixinPlugin implements IMixinConfigPlugin {
    @Override public void onLoad(String name) {}
    @Override public String getRefMapperConfig() { return null; }
    @Override public boolean shouldApplyMixin(String target,String mixin) {
        if (mixin.endsWith("SpoutMixin"))
            return getClass().getClassLoader().getResource("com/simibubi/create/content/fluids/spout/FillingBySpout.class") != null;
        if (mixin.contains("Kaleidoscope")) {
            var loader = getClass().getClassLoader();
            return loader.getResource("com/github/ysbbbbbb/kaleidoscopecookery/block/food/FoodBiteBlock.class") != null;
        }
        return true;
    }
    @Override public void acceptTargets(Set<String> own,Set<String> other) {}
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String n,ClassNode node,String m,IMixinInfo i) {}
    @Override public void postApply(String n,ClassNode node,String m,IMixinInfo i) {}
}
