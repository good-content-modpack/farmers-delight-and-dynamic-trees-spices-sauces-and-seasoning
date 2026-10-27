package com.bettercontent.betterspicyfarmers.tree;

import com.bettercontent.betterspicyfarmers.cultivation.CultivationContent;
import com.bettercontent.betterspicyfarmers.cultivation.SeasonalGrowth;
import com.ferreusveritas.dynamictrees.api.TreeHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;
import net.minecraftforge.common.ForgeHooks;
import java.util.List;

/** A harvestable shoot, not a branch replacement; no unchanged-log stripping reward exists. */
public final class CinnamonShootBlock extends BushBlock implements BonemealableBlock {
    public static final IntegerProperty AGE = IntegerProperty.create("age", 0, 3);
    public CinnamonShootBlock() {
        super(BlockBehaviour.Properties.copy(Blocks.SWEET_BERRY_BUSH).noCollission().randomTicks());
        registerDefaultState(stateDefinition.any().setValue(AGE, 0));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(AGE); }
    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return Block.box(4, 0, 4, 12, 4 + state.getValue(AGE) * 4, 12);
    }
    public static boolean liveStool(LevelReader level, BlockPos pos) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos trunk = pos.relative(side);
            if (!level.hasChunkAt(trunk)) continue;
            BlockState branchState = level.getBlockState(trunk);
            var branch = TreeHelper.getBranch(branchState);
            if (branch != null && branch.getFamily().getRegistryName().equals(TreeContent.id("cinnamon"))
                    && TreeHelper.isRooty(level.getBlockState(trunk.below())) && TreeHelper.getRadius(level, trunk) >= 3) return true;
        }
        return false;
    }
    @Override public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return super.canSurvive(state, level, pos) && liveStool(level, pos);
    }
    private boolean eligible(Level level, BlockPos pos) {
        return canSurvive(level.getBlockState(pos), level, pos) && SpiceTreeSpecies.physical(level, pos)
                && SeasonalGrowth.fertile(level, pos, "cinnamon_shoot");
    }
    @Override public void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!canSurvive(state, level, pos)) { level.destroyBlock(pos, false); return; }
        if (state.getValue(AGE) < 3 && eligible(level, pos)
                && ForgeHooks.onCropsGrowPre(level, pos, state, random.nextInt(8) == 0)) {
            level.setBlock(pos, state.cycle(AGE), 2);
            ForgeHooks.onCropsGrowPost(level, pos, state);
        }
    }
    @Override public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (player.getItemInHand(hand).isEmpty()) {
            if (!level.isClientSide) player.displayClientMessage(net.minecraft.network.chat.Component.translatable("info.better_spicy_farmers.cinnamon_shoot", state.getValue(AGE), 3), true);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (state.getValue(AGE) != 3 || !player.getItemInHand(hand).is(Items.SHEARS) || !liveStool(level, pos)) return InteractionResult.PASS;
        if (!level.isClientSide && level.removeBlock(pos, false)) {
            popResource(level, pos, new ItemStack(CultivationContent.item("cinnamon_bark"), 2));
            player.getItemInHand(hand).hurtAndBreak(1, player, p -> p.broadcastBreakEvent(hand));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
    @Override public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return state.getValue(AGE) == 3 ? List.of(new ItemStack(CultivationContent.item("cinnamon_bark"), 2)) : List.of();
    }
    @Override public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state, boolean client) {
        return state.getValue(AGE) < 3 && level instanceof Level actual && eligible(actual, pos);
    }
    @Override public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state) { return eligible(level, pos); }
    @Override public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state) {
        if (state.getValue(AGE) < 3 && eligible(level, pos)) level.setBlock(pos, state.cycle(AGE), 2);
    }
}
