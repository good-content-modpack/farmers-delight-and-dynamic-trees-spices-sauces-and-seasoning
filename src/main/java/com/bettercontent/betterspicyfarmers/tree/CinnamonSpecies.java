package com.bettercontent.betterspicyfarmers.tree;

import com.ferreusveritas.dynamictrees.api.TreeHelper;
import com.ferreusveritas.dynamictrees.block.leaves.LeavesProperties;
import com.ferreusveritas.dynamictrees.tree.family.Family;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

/** Four bounded basal coppice positions; cutting a shoot leaves the native living stool intact. */
public final class CinnamonSpecies extends SpiceTreeSpecies {
    public CinnamonSpecies(ResourceLocation name, Family family, LeavesProperties leaves) { super(name, family, leaves); }
    @Override public boolean postGrow(Level level, BlockPos root, BlockPos treePos, int fertility, boolean natural) {
        boolean result = super.postGrow(level, root, treePos, fertility, natural);
        if (!level.isClientSide && fertility > 0 && eligible(level, treePos)
                && TreeHelper.isRooty(level.getBlockState(root)) && TreeHelper.getRadius(level, treePos) >= 3) {
            Direction side = Direction.from2DDataValue(level.random.nextInt(4));
            BlockPos shoot = treePos.relative(side);
            if (level.hasChunkAt(shoot) && level.isEmptyBlock(shoot)
                    && TreeContent.CINNAMON_SHOOT.get().canSurvive(TreeContent.CINNAMON_SHOOT.get().defaultBlockState(), level, shoot)) {
                level.setBlock(shoot, TreeContent.CINNAMON_SHOOT.get().defaultBlockState(), 3);
            }
        }
        return result;
    }
}
