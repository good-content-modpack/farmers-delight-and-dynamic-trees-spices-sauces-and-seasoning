package com.bettercontent.betterspicyfarmers.seasoning.mixin;

import com.bettercontent.betterspicyfarmers.seasoning.PlacedFoodAdapters;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Block.class)
public abstract class PlacedBlockMixin {
    @Inject(method="setPlacedBy(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;)V",at=@At("RETURN"))
    private void spicy$place(Level level,BlockPos pos,BlockState state,LivingEntity placer,ItemStack stack,CallbackInfo ci) {
        if(PlacedFoodAdapters.remaining(state)>0) PlacedFoodAdapters.placed(level,pos,state,stack);
    }
}
