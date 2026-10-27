package com.bettercontent.betterspicyfarmers.natural.mixin;

import com.bettercontent.betterspicyfarmers.natural.NaturalWildObserver;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.ChunkStatus;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ChunkMap.class, remap = false)
public abstract class ChunkMapObserverMixin {
    @Shadow(remap = false) @Final private ServerLevel f_140133_;
    @Inject(method = "m_140292_(Lnet/minecraft/server/level/ChunkHolder;Lnet/minecraft/world/level/chunk/ChunkStatus;)Ljava/util/concurrent/CompletableFuture;",
            at = @At("HEAD"), require = 1, allow = 1, remap = false)
    private void natural$schedule(ChunkHolder holder, ChunkStatus status, CallbackInfoReturnable<?> ci) {
        NaturalWildObserver.scheduled(f_140133_, holder, status);
    }
}
