package com.bettercontent.betterspicyfarmers.tree;

import com.ferreusveritas.dynamictrees.block.FruitBlock;
import com.ferreusveritas.dynamictrees.systems.fruit.Fruit;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockBehaviour;

/** DT fruit feature places this under the dynamic clove canopy. */
public final class CloveFruit extends Fruit {
    public CloveFruit(ResourceLocation name) { super(name); }
    @Override protected FruitBlock createBlock(BlockBehaviour.Properties properties) { return new CloveFruitBlock(properties, this); }
    @Override public float seasonalFruitProductionFactor(com.ferreusveritas.dynamictrees.util.LevelContext context, net.minecraft.core.BlockPos pos) {
        return context.level() != null && com.bettercontent.betterspicyfarmers.cultivation.SeasonalGrowth.fertile(context.level(), pos, "clove_fruit") ? 1.0F : 0.0F;
    }
}
