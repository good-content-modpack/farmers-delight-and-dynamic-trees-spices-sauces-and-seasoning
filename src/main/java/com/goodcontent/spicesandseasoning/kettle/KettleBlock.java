package com.goodcontent.spicesandseasoning.kettle;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.network.NetworkHooks;

public final class KettleBlock extends BaseEntityBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final IntegerProperty STAGE = IntegerProperty.create("stage", 0, 3);
    public KettleBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(STAGE, 0));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<net.minecraft.world.level.block.Block, BlockState> builder) {
        builder.add(FACING, STAGE);
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }
    @Override public BlockState rotate(BlockState state, Rotation rotation) { return state.setValue(FACING, rotation.rotate(state.getValue(FACING))); }
    @Override public BlockState mirror(BlockState state, Mirror mirror) { return state.rotate(mirror.getRotation(state.getValue(FACING))); }
    @Override public RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new KettleBlockEntity(pos, state); }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, KettleContent.ENTITY.get(), KettleBlockEntity::tick);
    }
    @Override public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof KettleBlockEntity kettle)) return InteractionResult.PASS;
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (kettle.invalidState()) {
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.spices_and_seasoning.invalid_batch"), true);
            return InteractionResult.CONSUME;
        }
        ItemStack held = player.getItemInHand(hand);
        if (held.is(Items.WATER_BUCKET)) {
            int inserted = kettle.water.fill(new FluidStack(Fluids.WATER, 1000), IFluidHandler.FluidAction.EXECUTE);
            if (inserted > 0) {
                replaceOne(player, hand, new ItemStack(Items.BUCKET));
                if (inserted < 1000) give(player, RecoveryFlaskItem.containing(1000 - inserted));
                return InteractionResult.CONSUME;
            }
        }
        if (held.is(KettleContent.RECOVERY.get())) {
            int amount = RecoveryFlaskItem.water(held);
            if (amount > 0 && kettle.water.getSpace() >= amount && kettle.water.fill(new FluidStack(Fluids.WATER, amount),
                    IFluidHandler.FluidAction.SIMULATE) == amount) {
                kettle.water.fill(new FluidStack(Fluids.WATER, amount), IFluidHandler.FluidAction.EXECUTE);
                replaceOne(player, hand, ItemStack.EMPTY);
                return InteractionResult.CONSUME;
            }
        }
        if (player instanceof ServerPlayer server) NetworkHooks.openScreen(server, kettle, pos);
        return InteractionResult.CONSUME;
    }
    private static void replaceOne(Player player, InteractionHand hand, ItemStack remainder) {
        ItemStack held = player.getItemInHand(hand);
        held.shrink(1);
        if (held.isEmpty()) player.setItemInHand(hand, remainder);
        else give(player, remainder);
    }
    private static void give(Player player, ItemStack stack) {
        if (!stack.isEmpty() && !player.getInventory().add(stack)) player.drop(stack, false);
    }
    @Override public List<ItemStack> getDrops(BlockState state, LootParams.Builder loot) {
        var drops = super.getDrops(state, loot);
        if (loot.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof KettleBlockEntity kettle
                && kettle.hasRecoveryDrop()) {
            // The tagged block is paid by removal, either side of the native loot query.
            return drops.stream().filter(stack -> !stack.is(KettleContent.KETTLE_ITEM.get())).toList();
        }
        return drops;
    }
    @Override public void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moving) {
        if (!state.is(replacement.getBlock()) && !level.isClientSide && level.getBlockEntity(pos) instanceof KettleBlockEntity kettle)
            for (ItemStack stack : kettle.salvage()) popResource(level, pos, stack);
        super.onRemove(state, level, pos, replacement, moving);
    }
}
