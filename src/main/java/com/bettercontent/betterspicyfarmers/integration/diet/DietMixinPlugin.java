package com.bettercontent.betterspicyfarmers.integration.diet;

import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.*;
import java.util.*;

public final class DietMixinPlugin implements IMixinConfigPlugin {
    @Override public void onLoad(String mixinPackage) {}
    @Override public String getRefMapperConfig() { return null; }
    @Override public boolean shouldApplyMixin(String targetClassName,String mixinClassName) {
        return getClass().getClassLoader().getResource("com/illusivesoulworks/diet/api/DietApi.class")!=null;
    }
    @Override public void acceptTargets(Set<String> own,Set<String> other) {}
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String name,ClassNode node,String mixin,IMixinInfo info) {}
    @Override public void postApply(String name,ClassNode node,String mixin,IMixinInfo info) {}
}
