package com.goodcontent.spicesandseasoning.runtime.mixin;

import com.goodcontent.spicesandseasoning.api.SpiceApi;
import com.goodcontent.spicesandseasoning.core.SpiceMath;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Keep Item.use's native interaction result/start lifecycle, relaxing ONLY its food eligibility. */
@Mixin(Item.class)
public abstract class SpiceEatingMixin {
    @Redirect(method = "use", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/player/Player;canEat(Z)Z"))
    private boolean spice$canEat(Player player, boolean alwaysEat, Level level, Player user, InteractionHand hand) {
        return player.canEat(alwaysEat) || SpiceMath.allowsExtraBite(player.getFoodData().getFoodLevel(),
                player.getFoodData().getSaturationLevel(), () -> SpiceApi.resolveUnits(player, player.getItemInHand(hand)));
    }
}
