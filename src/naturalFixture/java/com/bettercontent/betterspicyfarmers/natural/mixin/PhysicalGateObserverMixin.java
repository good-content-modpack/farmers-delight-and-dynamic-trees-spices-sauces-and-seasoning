package com.bettercontent.betterspicyfarmers.natural.mixin;

import com.bettercontent.betterspicyfarmers.cultivation.SpicePlantBlock;
import com.bettercontent.betterspicyfarmers.natural.NaturalWildObserver;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelReader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = SpicePlantBlock.class, remap = false)
public abstract class PhysicalGateObserverMixin {
    @Inject(method = "physicalEligible(Lnet/minecraft/world/level/LevelReader;Lnet/minecraft/core/BlockPos;)Z",
            at = @At("RETURN"), require = 1, allow = 1, remap = false)
    private void natural$physical(LevelReader level, BlockPos pos, CallbackInfoReturnable<Boolean> ci) {
        NaturalWildObserver.physical((SpicePlantBlock)(Object)this, level, pos, ci.getReturnValueZ());
    }
}
