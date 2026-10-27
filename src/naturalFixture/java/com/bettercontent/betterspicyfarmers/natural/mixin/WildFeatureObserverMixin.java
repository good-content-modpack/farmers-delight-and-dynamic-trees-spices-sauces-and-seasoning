package com.bettercontent.betterspicyfarmers.natural.mixin;

import com.bettercontent.betterspicyfarmers.cultivation.WildSpiceFeature;
import com.bettercontent.betterspicyfarmers.natural.NaturalWildObserver;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.SimpleBlockConfiguration;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.LocalCapture;

/** Shipping-SRG-only. Never include in the production mod or a mapped development launch. */
@Mixin(value = WildSpiceFeature.class, remap = false)
public abstract class WildFeatureObserverMixin {
    @Inject(method = "m_142674_(Lnet/minecraft/world/level/levelgen/feature/FeaturePlaceContext;)Z",
            at = @At("HEAD"), require = 1, allow = 1, remap = false)
    private void natural$head(FeaturePlaceContext<SimpleBlockConfiguration> context,
                             CallbackInfoReturnable<Boolean> ci) {
        NaturalWildObserver.enter((WildSpiceFeature)(Object)this, context);
    }

    @Inject(method = "m_142674_(Lnet/minecraft/world/level/levelgen/feature/FeaturePlaceContext;)Z",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/WorldGenLevel;m_7731_(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z",
                    shift = At.Shift.AFTER, remap = false),
            locals = LocalCapture.CAPTURE_FAILHARD, require = 1, allow = 1, remap = false)
    private void natural$after(FeaturePlaceContext<SimpleBlockConfiguration> context,
                              CallbackInfoReturnable<Boolean> ci, WorldGenLevel level,
                              boolean placed, int attempt, int x, int z, BlockPos pos, BlockState state) {
        NaturalWildObserver.after(context, level, attempt, pos, state);
    }

    @Inject(method = "m_142674_(Lnet/minecraft/world/level/levelgen/feature/FeaturePlaceContext;)Z",
            at = @At("RETURN"), require = 2, allow = 2, remap = false)
    private void natural$return(FeaturePlaceContext<SimpleBlockConfiguration> context,
                               CallbackInfoReturnable<Boolean> ci) {
        NaturalWildObserver.exit(context, ci.getReturnValueZ());
    }
}
