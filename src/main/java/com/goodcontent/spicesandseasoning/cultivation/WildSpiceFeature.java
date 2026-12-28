package com.goodcontent.spicesandseasoning.cultivation;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.SimpleBlockConfiguration;

/** New-chunk feature only: twelve bounded local attempts, no biome scans or forced loads. */
public final class WildSpiceFeature extends Feature<SimpleBlockConfiguration> {
    public WildSpiceFeature() { super(SimpleBlockConfiguration.CODEC); }
    @Override public boolean place(FeaturePlaceContext<SimpleBlockConfiguration> context) {
        var level=context.level();
        if(!level.getLevel().dimension().equals(Level.OVERWORLD)) return false;
        boolean placed=false;
        for(int i=0;i<12;i++) {
            int x=context.origin().getX()+context.random().nextInt(8);
            int z=context.origin().getZ()+context.random().nextInt(8);
            if (!level.hasChunk(x >> 4,z >> 4)) continue;
            int top=level.getHeight(Heightmap.Types.WORLD_SURFACE_WG,x,z);
            var state=context.config().toPlace().getState(context.random(),new BlockPos(x,top,z));
            if (!(state.getBlock() instanceof SpicePlantBlock plant)) continue;
            int maxDepth=plant.kind.maxLight < 15 ? 12 : 0;
            int leafCover=0;
            boolean solidCover=false;
            for (int depth=0; depth<=maxDepth && top-depth>level.getMinBuildHeight(); depth++) {
                var pos=new BlockPos(x,top-depth,z);
                if (level.isOutsideBuildHeight(pos)) continue;
                var existing=level.getBlockState(pos);
                if (existing.isAir() && state.canSurvive(level,pos)
                        && plant.physicalEligible(level,pos,WildSpiceShelter.estimate(leafCover,solidCover))
                        && level.setBlock(pos,state,2)) { placed=true; break; }
                if (existing.is(BlockTags.LEAVES)) leafCover++;
                else if (existing.canOcclude()) solidCover=true;
            }
        }
        return placed;
    }
}
