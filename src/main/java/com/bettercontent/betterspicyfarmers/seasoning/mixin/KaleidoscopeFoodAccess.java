package com.bettercontent.betterspicyfarmers.seasoning.mixin;

import com.github.ysbbbbbb.kaleidoscopecookery.block.food.FoodBiteBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Invoker;

@Pseudo
@Mixin(value = FoodBiteBlock.class, remap = false)
public interface KaleidoscopeFoodAccess {
    @Invoker("eat") InteractionResult spicy$eatOriginal(Level level, BlockPos pos, BlockState state, Player player);
}
