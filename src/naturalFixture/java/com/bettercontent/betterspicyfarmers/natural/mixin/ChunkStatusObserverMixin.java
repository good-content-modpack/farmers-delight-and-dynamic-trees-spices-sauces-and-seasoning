package com.bettercontent.betterspicyfarmers.natural.mixin;

import com.bettercontent.betterspicyfarmers.natural.NaturalWildObserver;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.function.Function;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ThreadedLevelLightEngine;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ChunkStatus.class, remap = false)
public abstract class ChunkStatusObserverMixin {
    @Inject(method = "m_280308_(Ljava/util/concurrent/Executor;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/level/chunk/ChunkGenerator;Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructureTemplateManager;Lnet/minecraft/server/level/ThreadedLevelLightEngine;Ljava/util/function/Function;Ljava/util/List;)Ljava/util/concurrent/CompletableFuture;",
            at = @At("HEAD"), require = 1, allow = 1, remap = false)
    private void natural$generate(Executor executor, ServerLevel level, ChunkGenerator generator,
                                  StructureTemplateManager structures, ThreadedLevelLightEngine light,
                                  Function<?, ?> fullConverter, List<ChunkAccess> chunks,
                                  CallbackInfoReturnable<?> ci) {
        NaturalWildObserver.generating(level, (ChunkStatus)(Object)this, chunks);
    }
}
