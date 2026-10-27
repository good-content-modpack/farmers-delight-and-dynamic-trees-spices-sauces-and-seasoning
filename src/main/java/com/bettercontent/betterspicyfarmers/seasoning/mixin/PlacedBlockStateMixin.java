package com.bettercontent.betterspicyfarmers.seasoning.mixin;

import com.bettercontent.betterspicyfarmers.seasoning.PlacedFoodAdapters;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Observe the state dispatch before it invokes any concrete block's removal override. */
@Mixin(BlockBehaviour.BlockStateBase.class)
public abstract class PlacedBlockStateMixin {
    @Inject(method="onRemove(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Z)V",at=@At("HEAD"))
    private void spicy$clear(Level level,BlockPos pos,BlockState after,boolean moving,CallbackInfo ci) {
        BlockState before=(BlockState)(Object)this;
        PlacedFoodAdapters.replaced(level,pos,before,after);
    }
}
