package com.bettercontent.betterspicyfarmers.tree;

import com.bettercontent.betterspicyfarmers.cultivation.SeasonalGrowth;
import com.ferreusveritas.dynamictrees.api.treedata.TreePart;
import com.ferreusveritas.dynamictrees.block.leaves.LeavesProperties;
import com.ferreusveritas.dynamictrees.block.rooty.RootyBlock;
import com.ferreusveritas.dynamictrees.tree.family.Family;
import com.ferreusveritas.dynamictrees.tree.species.Species;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;

/** DT retains growth signals, root fertility, disease, rot, seeds, felling and animation. */
public class SpiceTreeSpecies extends Species {
    public SpiceTreeSpecies(ResourceLocation name, Family family, LeavesProperties leaves) { super(name, family, leaves); }
    public static boolean physical(LevelReader level, BlockPos pos) {
        var biome = level.getBiome(pos).value();
        return biome.getBaseTemperature() >= 0.65F && biome.getModifiedClimateSettings().downfall() >= 0.6F
                && level.getRawBrightness(pos, 0) >= 8;
    }
    @Override public boolean generate(com.ferreusveritas.dynamictrees.worldgen.GenerationContext context) {
        return context.levelContext().dimensionKey().equals(Level.OVERWORLD) && super.generate(context);
    }
    public boolean eligible(Level level, BlockPos pos) {
        return physical(level, pos) && SeasonalGrowth.fertile(level, pos, getRegistryName().getPath() + "_sapling");
    }
    @Override public float seasonalGrowthFactor(com.ferreusveritas.dynamictrees.util.LevelContext context, BlockPos pos) {
        // DT queries this at opaque root soil. Physical eligibility belongs to grow's treePos,
        // not the soil's intrinsically dark interior; keep this hook strictly seasonal.
        return context.level() != null && SeasonalGrowth.fertile(context.level(), pos, getRegistryName().getPath() + "_sapling") ? 1.0F : 0.0F;
    }
    @Override public float seasonalFruitProductionFactor(com.ferreusveritas.dynamictrees.util.LevelContext context, BlockPos pos) {
        return context.level() != null && SeasonalGrowth.fertile(context.level(), pos, getRegistryName().getPath() + "_sapling") ? 1.0F : 0.0F;
    }
    @Override public boolean canSaplingGrowNaturally(Level level, BlockPos pos) {
        return eligible(level, pos) && super.canSaplingGrowNaturally(level, pos);
    }
    @Override public boolean canSaplingConsumeBoneMeal(LevelReader level, BlockPos pos) {
        return level instanceof Level actual && eligible(actual, pos) && super.canSaplingConsumeBoneMeal(level, pos);
    }
    @Override public boolean canSaplingGrowAfterBoneMeal(Level level, RandomSource random, BlockPos pos) {
        return eligible(level, pos) && super.canSaplingGrowAfterBoneMeal(level, random, pos);
    }
    @Override public boolean grow(Level level, RootyBlock soil, BlockPos root, int fertility, TreePart tree,
                                  BlockPos treePos, RandomSource random, boolean natural) {
        // Pausing growth never destroys an established native tree in winter.
        if (!eligible(level, treePos)) return true;
        return super.grow(level, soil, root, fertility, tree, treePos, random, natural);
    }
}
