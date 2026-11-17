package com.bettercontent.betterspicyfarmers.seasoning.mixin;

import com.bettercontent.betterspicyfarmers.seasoning.SpoutSeasoning;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.fluids.FluidStack;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets="com.simibubi.create.content.fluids.spout.FillingBySpout",remap=false)
public abstract class SpoutMixin {
    @Inject(method="canItemBeFilled",at=@At("HEAD"),cancellable=true,remap=false)
    private static void spicy$food(Level level,ItemStack item,CallbackInfoReturnable<Boolean> cir) {
        if(SpoutSeasoning.capacity(item)) cir.setReturnValue(true);
    }
    @Inject(method="getRequiredAmountForItem",at=@At("HEAD"),cancellable=true,remap=false)
    private static void spicy$amount(Level level,ItemStack item,FluidStack fluid,CallbackInfoReturnable<Integer> cir) {
        if(SpoutSeasoning.food(item) && com.bettercontent.betterspicyfarmers.sauce.SauceContent.id(fluid.getFluid())!=null)
            cir.setReturnValue(SpoutSeasoning.capacity(item) && SpoutSeasoning.sauce(fluid)!=null ? 50 : -1);
    }
    @Inject(method="fillItem",at=@At("HEAD"),cancellable=true,remap=false)
    private static void spicy$fill(Level level,int required,ItemStack item,FluidStack fluid,CallbackInfoReturnable<ItemStack> cir) {
        if(SpoutSeasoning.food(item) && com.bettercontent.betterspicyfarmers.sauce.SauceContent.id(fluid.getFluid())!=null)
            cir.setReturnValue(SpoutSeasoning.fill(required,item,fluid));
    }
}
