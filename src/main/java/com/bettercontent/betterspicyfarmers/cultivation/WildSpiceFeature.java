package com.bettercontent.betterspicyfarmers.cultivation;

import net.minecraft.core.BlockPos;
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
            BlockPos pos=new BlockPos(x,level.getHeight(Heightmap.Types.WORLD_SURFACE_WG,x,z),z);
            var state=context.config().toPlace().getState(context.random(),pos);
            if(!level.hasChunkAt(pos) || !level.isEmptyBlock(pos) || !state.canSurvive(level,pos)) continue;
            if(state.getBlock() instanceof SpicePlantBlock plant && plant.physicalEligible(level,pos)) {
                level.setBlock(pos,state,2); placed=true;
            }
        }
        return placed;
    }
}
