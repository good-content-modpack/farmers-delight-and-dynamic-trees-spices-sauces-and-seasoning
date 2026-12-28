package com.goodcontent.spicesandseasoning.tree;

import com.goodcontent.spicesandseasoning.cultivation.CultivationContent;
import com.goodcontent.spicesandseasoning.cultivation.SeasonalGrowth;
import com.ferreusveritas.dynamictrees.api.TreeRegistry;
import com.ferreusveritas.dynamictrees.block.FruitBlock;
import com.ferreusveritas.dynamictrees.systems.fruit.Fruit;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.common.ForgeHooks;
import java.util.List;

/** age 0: forming; 1: unopened spice buds; 2: flowers; 3: propagation fruit.
 * Removing buds consumes this fruit site. Flowers cannot also become spice.
 */
public final class CloveFruitBlock extends FruitBlock {
    public CloveFruitBlock(BlockBehaviour.Properties properties, Fruit fruit) { super(properties, fruit); }
    private boolean eligible(Level level, BlockPos pos) {
        return isSupported(level, pos, level.getBlockState(pos)) && SpiceTreeSpecies.physical(level, pos)
                && SeasonalGrowth.fertile(level, pos, "clove_fruit");
    }
    @Override public void doTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!isSupported(level, pos, state)) { drop(level, pos, state); return; }
        // Deliberately do not call DT FruitBlock.doTick: its outOfSeason destroys fruit.
        // Native SS eligibility instead pauses buds/flowers, with native greenhouse exceptions.
        if (getAge(state) < getMaxAge() && eligible(level, pos)
                && ForgeHooks.onCropsGrowPre(level, pos, state, random.nextFloat() < fruit.getGrowthChance())) {
            level.setBlock(pos, state.setValue(fruit.getAgeProperty(), getAge(state) + 1), 2);
            ForgeHooks.onCropsGrowPost(level, pos, state);
        } else if (getAge(state) == getMaxAge() && eligible(level, pos)) {
            // Preserve native fruit shedding / DT seed-item natural propagation when ripe.
            tickMature(level, pos, state);
        }
    }
    private ItemStack harvest(BlockState state) {
        return switch (getAge(state)) {
            case 1 -> new ItemStack(CultivationContent.item("cloves"), 2);
            case 3 -> TreeRegistry.findSpecies(TreeContent.id("clove")).getSeedStack(1);
            default -> ItemStack.EMPTY;
        };
    }
    @Override public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        ItemStack result = harvest(state);
        if (player.getItemInHand(hand).isEmpty() && (player.isShiftKeyDown() || result.isEmpty())) {
            if (!level.isClientSide) player.displayClientMessage(net.minecraft.network.chat.Component.translatable("info.spices_and_seasoning.clove_fruit", getAge(state), 3), true);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (result.isEmpty()) return InteractionResult.PASS;
        if (!level.isClientSide && level.removeBlock(pos, false)) popResource(level, pos, result);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
    @Override public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        ItemStack result = harvest(state);
        return result.isEmpty() ? List.of() : List.of(result);
    }
    @Override public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state, boolean client) {
        return super.isValidBonemealTarget(level, pos, state, client) && getAge(state) < getMaxAge()
                && level instanceof Level actual && eligible(actual, pos);
    }
    @Override public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state) {
        return isValidBonemealTarget(level, pos, state, level.isClientSide);
    }
    @Override public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state) {
        if (isValidBonemealTarget(level, pos, state, false)) level.setBlock(pos, state.setValue(fruit.getAgeProperty(), getAge(state) + 1), 2);
    }
}
