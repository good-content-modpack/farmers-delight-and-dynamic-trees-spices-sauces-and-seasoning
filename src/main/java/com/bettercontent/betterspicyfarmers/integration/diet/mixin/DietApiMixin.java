package com.bettercontent.betterspicyfarmers.integration.diet.mixin;

import com.bettercontent.betterspicyfarmers.integration.diet.DietIntegration;

import com.bettercontent.betterspicyfarmers.api.SpiceApi;
import com.illusivesoulworks.diet.api.type.IDietResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import java.util.List;

@Pseudo
@Mixin(targets="com.illusivesoulworks.diet.common.DietApiImpl",remap=false,priority=1100)
public abstract class DietApiMixin {
    // Modify the return value before Physiology's dairy RETURN injection. A cancellable
    // RETURN handler short-circuits later mixins even when this item has zero Spice.
    @ModifyReturnValue(method="get(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/ItemStack;)Lcom/illusivesoulworks/diet/api/type/IDietResult;",at=@At("RETURN"),remap=false)
    private IDietResult spicy$single(IDietResult original,Player player,ItemStack stack) {
        return DietIntegration.decorate(player,stack,original);
    }
    @ModifyReturnValue(method="get(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/ItemStack;IF)Lcom/illusivesoulworks/diet/api/type/IDietResult;",at=@At("RETURN"),remap=false)
    private IDietResult spicy$serving(IDietResult original,Player player,ItemStack stack,int nutrition,float saturation) {
        return DietIntegration.decorate(player,stack,original);
    }
    @ModifyReturnValue(method="get(Lnet/minecraft/world/entity/player/Player;Ljava/util/List;IF)Lcom/illusivesoulworks/diet/api/type/IDietResult;",at=@At("RETURN"),remap=false)
    private IDietResult spicy$components(IDietResult original,Player player,List<ItemStack> stacks,int nutrition,float saturation) {
        double units=stacks.stream().mapToDouble(s -> SpiceApi.resolveUnits(player,s)*s.getCount()).sum();
        return DietIntegration.decorate(player,units,original);
    }
}
