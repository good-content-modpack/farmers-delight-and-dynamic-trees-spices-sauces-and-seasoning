package com.bettercontent.betterspicyfarmers.seasoning.mixin;

import com.bettercontent.betterspicyfarmers.seasoning.KaleidoscopePlacedFood;
import com.github.ysbbbbbb.kaleidoscopecookery.block.food.FoodBiteOneByTwoBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Pinned KC pair placement omits super; ordinary and 3x3 already reach Spice's Block hook. */
@Pseudo
@Mixin(value = FoodBiteOneByTwoBlock.class, remap = false)
public abstract class KaleidoscopePairPlacementMixin {
    @Inject(method = {"setPlacedBy", "m_6402_"}, at = @At("RETURN"), require = 1, remap = false)
    private void spicy$placedPair(Level level, BlockPos pos, BlockState state, LivingEntity actor,
                                  ItemStack original, CallbackInfo ci) {
        KaleidoscopePlacedFood.placedOneByTwo(level, pos, state, original);
    }
}
