package com.bettercontent.betterspicyfarmers.runtime.mixin;

import com.bettercontent.betterspicyfarmers.runtime.SpiceRuntime;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Vanilla has no absorption-bypass tag. Scope to Player.actuallyHurt and this one damage identity.
 * Absorption remains untouched, including while native injury/death hooks run. */
@Mixin(Player.class)
public abstract class SpiceAbsorptionMixin {
    @Redirect(method = "actuallyHurt", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/player/Player;getAbsorptionAmount()F"))
    private float spice$ignoreAbsorption(Player player, DamageSource source, float amount) {
        return SpiceRuntime.isConsumption(source) ? 0 : player.getAbsorptionAmount();
    }

    @Redirect(method = "actuallyHurt", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/player/Player;setAbsorptionAmount(F)V"))
    private void spice$preserveAbsorption(Player player, float value, DamageSource source, float amount) {
        if (!SpiceRuntime.isConsumption(source)) player.setAbsorptionAmount(value);
    }
}
