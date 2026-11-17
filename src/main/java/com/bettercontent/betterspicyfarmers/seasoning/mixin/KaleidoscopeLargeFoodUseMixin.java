package com.bettercontent.betterspicyfarmers.seasoning.mixin;

import com.bettercontent.betterspicyfarmers.seasoning.KaleidoscopePlacedFood;
import com.github.ysbbbbbb.kaleidoscopecookery.block.food.FoodBiteThreeByThreeBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Native 3x3 overrides use; its INVOKE owner differs from the base food family. */
@Pseudo
@Mixin(value = FoodBiteThreeByThreeBlock.class, remap = false)
public abstract class KaleidoscopeLargeFoodUseMixin {
    @Redirect(method = {"use", "m_6227_"}, at = @At(value = "INVOKE", target =
            "Lcom/github/ysbbbbbb/kaleidoscopecookery/block/food/FoodBiteThreeByThreeBlock;eat(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/entity/player/Player;)Lnet/minecraft/world/InteractionResult;"),
            require = 2, remap = false)
    private InteractionResult spicy$observedLargeBite(FoodBiteThreeByThreeBlock food, Level level,
                                                       BlockPos pos, BlockState state, Player player) {
        return KaleidoscopePlacedFood.eat(food, level, pos, state, player,
                () -> ((KaleidoscopeFoodAccess)food).spicy$eatOriginal(level, pos, state, player));
    }
}
