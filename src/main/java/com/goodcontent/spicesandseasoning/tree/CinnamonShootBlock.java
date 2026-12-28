package com.goodcontent.spicesandseasoning.tree;

import com.goodcontent.spicesandseasoning.cultivation.CultivationContent;
import com.goodcontent.spicesandseasoning.cultivation.SeasonalGrowth;
import com.ferreusveritas.dynamictrees.api.TreeHelper;
import net.minecraft.core.BlockPos;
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
    private static CinnamonStoolSupport stool(LevelReader level, BlockPos pos) {
        return CinnamonStoolSupport.scan(pos, level::hasChunkAt, trunk -> {
            var branch = TreeHelper.getBranch(level.getBlockState(trunk));
            return branch != null && branch.getFamily().getRegistryName().equals(TreeContent.id("cinnamon"))
                    && TreeHelper.isRooty(level.getBlockState(trunk.below())) && TreeHelper.getRadius(level, trunk) >= 3;
        });
    }

    public static boolean liveStool(LevelReader level, BlockPos pos) {
        return stool(level, pos) == CinnamonStoolSupport.LIVE;
    }
    @Override public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return super.canSurvive(state, level, pos) && stool(level, pos) != CinnamonStoolSupport.ABSENT;
    }
    private boolean eligible(Level level, BlockPos pos) {
        return super.canSurvive(level.getBlockState(pos), level, pos) && liveStool(level, pos) && SpiceTreeSpecies.physical(level, pos)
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
            ItemStack offhand = player.getOffhandItem();
            if (hand == InteractionHand.MAIN_HAND && (offhand.is(Items.SHEARS)
                    || offhand.getItem() instanceof net.minecraft.world.item.BoneMealItem)) return InteractionResult.PASS;
            if (!level.isClientSide) player.displayClientMessage(net.minecraft.network.chat.Component.translatable("info.spices_and_seasoning.cinnamon_shoot", state.getValue(AGE), 3), true);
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
        ItemStack tool = params.getOptionalParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.TOOL);
        var origin = params.getOptionalParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN);
        return state.getValue(AGE) == 3 && tool != null && tool.is(Items.SHEARS) && origin != null
                && liveStool(params.getLevel(), BlockPos.containing(origin))
                ? List.of(new ItemStack(CultivationContent.item("cinnamon_bark"), 2)) : List.of();
    }
    @Override public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state, boolean client) {
        return state.getValue(AGE) < 3 && level instanceof Level actual && eligible(actual, pos);
    }
    @Override public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state) { return eligible(level, pos); }
    @Override public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state) {
        if (state.getValue(AGE) < 3 && eligible(level, pos)) level.setBlock(pos, state.cycle(AGE), 2);
    }
}
