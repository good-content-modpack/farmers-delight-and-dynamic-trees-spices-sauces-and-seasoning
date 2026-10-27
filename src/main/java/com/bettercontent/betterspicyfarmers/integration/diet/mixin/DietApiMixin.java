package com.bettercontent.betterspicyfarmers.integration.diet.mixin;

import com.bettercontent.betterspicyfarmers.integration.diet.DietIntegration;

import com.bettercontent.betterspicyfarmers.api.SpiceApi;
import com.illusivesoulworks.diet.api.type.IDietResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import java.util.List;

@Pseudo
@Mixin(targets="com.illusivesoulworks.diet.common.DietApiImpl",remap=false)
public abstract class DietApiMixin {
    @Inject(method="get(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/ItemStack;)Lcom/illusivesoulworks/diet/api/type/IDietResult;",at=@At("RETURN"),cancellable=true,remap=false)
    private void spicy$single(Player player,ItemStack stack,CallbackInfoReturnable<IDietResult> cir) {
        cir.setReturnValue(DietIntegration.decorate(player,stack,cir.getReturnValue()));
    }
    @Inject(method="get(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/ItemStack;IF)Lcom/illusivesoulworks/diet/api/type/IDietResult;",at=@At("RETURN"),cancellable=true,remap=false)
    private void spicy$serving(Player player,ItemStack stack,int nutrition,float saturation,CallbackInfoReturnable<IDietResult> cir) {
        cir.setReturnValue(DietIntegration.decorate(player,stack,cir.getReturnValue()));
    }
    @Inject(method="get(Lnet/minecraft/world/entity/player/Player;Ljava/util/List;IF)Lcom/illusivesoulworks/diet/api/type/IDietResult;",at=@At("RETURN"),cancellable=true,remap=false)
    private void spicy$components(Player player,List<ItemStack> stacks,int nutrition,float saturation,CallbackInfoReturnable<IDietResult> cir) {
        double units=stacks.stream().mapToDouble(s -> SpiceApi.resolveUnits(player,s)*s.getCount()).sum();
        cir.setReturnValue(DietIntegration.decorate(player,units,cir.getReturnValue()));
    }
}
