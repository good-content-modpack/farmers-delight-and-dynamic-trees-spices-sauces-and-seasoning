package com.bettercontent.betterspicyfarmers.seasoning.mixin;

import com.bettercontent.betterspicyfarmers.seasoning.KaleidoscopePlacedFood;
import com.github.ysbbbbbb.kaleidoscopecookery.block.food.FoodBiteBlock;
import net.minecraft.world.food.FoodData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Observe the two native post-quality arguments, then invoke the exact original FoodData action. */
@Pseudo
@Mixin(value = FoodBiteBlock.class, remap = false)
public abstract class KaleidoscopeHungerMixin {
    @Redirect(method = "eat", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/food/FoodData;eat(IF)V", remap = true), require = 1, remap = false)
    private void spicy$actualNativeHunger(FoodData food, int nutrition, float saturation) {
        KaleidoscopePlacedFood.observeHunger(food, nutrition, saturation);
    }
}
