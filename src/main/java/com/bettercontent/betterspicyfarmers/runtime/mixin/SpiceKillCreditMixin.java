package com.bettercontent.betterspicyfarmers.runtime.mixin;

import com.bettercontent.betterspicyfarmers.runtime.SpiceRuntime;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A recent attacker is not the killer of a self-paid serving. Do not erase combat state globally. */
@Mixin(LivingEntity.class)
public abstract class SpiceKillCreditMixin {
    @Inject(method = "getKillCredit", at = @At("HEAD"), cancellable = true)
    private void spice$noStaleAttackerReward(CallbackInfoReturnable<LivingEntity> cir) {
        if (SpiceRuntime.isPaying((LivingEntity) (Object) this)) cir.setReturnValue(null);
    }
}
