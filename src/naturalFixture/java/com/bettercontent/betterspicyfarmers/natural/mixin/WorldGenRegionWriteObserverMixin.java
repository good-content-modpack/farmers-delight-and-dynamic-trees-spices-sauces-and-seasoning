package com.bettercontent.betterspicyfarmers.natural.mixin;

import com.bettercontent.betterspicyfarmers.natural.NaturalWildObserver;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = WorldGenRegion.class, remap = false)
public abstract class WorldGenRegionWriteObserverMixin {
    @Inject(method = "m_6933_(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z",
            at = @At("RETURN"), require = 2, allow = 2, remap = false)
    private void natural$write(BlockPos pos, BlockState state, int flags, int depth,
                               CallbackInfoReturnable<Boolean> ci) {
        NaturalWildObserver.writeReturned((WorldGenRegion)(Object)this, pos, state, flags, depth, ci.getReturnValueZ());
    }
}
