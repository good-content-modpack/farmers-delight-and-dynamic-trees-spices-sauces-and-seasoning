package com.goodcontent.spicesandseasoning.runtime.mixin;

import com.goodcontent.spicesandseasoning.runtime.SpiceRuntime;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Suppress stale kill credit only at the actual death caused by a paid serving. */
@Mixin(ServerPlayer.class)
public abstract class SpiceKillCreditMixin {
    @Redirect(method = "die", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerPlayer;getKillCredit()Lnet/minecraft/world/entity/LivingEntity;"))
    private LivingEntity spice$noStaleAttackerReward(ServerPlayer player, DamageSource fatalSource) {
        return SpiceRuntime.isConsumption(fatalSource) ? null : player.getKillCredit();
    }
}
