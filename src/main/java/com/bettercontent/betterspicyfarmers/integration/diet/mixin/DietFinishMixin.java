package com.bettercontent.betterspicyfarmers.integration.diet.mixin;

import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A completed animation is not necessarily a paid serving (e.g. full-thirst typed drinks). */
@Pseudo
@Mixin(targets="com.illusivesoulworks.diet.common.capability.DietCapabilityEventsListener",remap=false)
public abstract class DietFinishMixin {
    @Inject(method="finishItemUse",at=@At("HEAD"),cancellable=true,remap=false)
    private static void spicy$paidOnly(LivingEntityUseItemEvent.Finish event,CallbackInfo ci) {
        if(ItemStack.matches(event.getItem(),event.getResultStack())) ci.cancel();
    }
}
