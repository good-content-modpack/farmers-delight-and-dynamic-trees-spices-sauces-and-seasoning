package com.bettercontent.betterspicyfarmers.integration.diet;

import com.bettercontent.betterspicyfarmers.api.SpiceApi;
import com.illusivesoulworks.diet.api.type.IDietResult;
import com.illusivesoulworks.diet.common.data.group.DietGroups;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Loaded only when Diet is present. Native Diet remains the only award owner. */
public final class DietIntegration {
    private DietIntegration() {}
    public static void register() { /* Mixins decorate serving results, not an extra eating listener. */ }
    public static IDietResult decorate(Player player, double units, IDietResult original) {
        if (player==null) return original;
        var spice=DietGroups.getGroup(player.level(),"spice").orElse(null);
        var map=SpiceResult.decorate(original.get(),g -> g.getName().equals("spice"),spice,units,
                !player.isCreative() && !player.isSpectator());
        return () -> map;
    }
    public static IDietResult once(IDietResult result) {
        var map=result.get();
        boolean positive=map.entrySet().stream().anyMatch(e -> e.getKey().getName().equals("spice") && e.getValue()>0);
        if(!positive || com.bettercontent.betterspicyfarmers.seasoning.ServingContext.claimSpice()) return result;
        var without=new java.util.LinkedHashMap<>(map);
        without.keySet().removeIf(g -> g.getName().equals("spice"));
        return () -> without;
    }
    public static IDietResult decorate(Player player, ItemStack stack, IDietResult original) {
        return decorate(player,SpiceApi.resolveUnits(player,com.bettercontent.betterspicyfarmers.seasoning.ServingContext.currentOr(stack)),original);
    }
}
