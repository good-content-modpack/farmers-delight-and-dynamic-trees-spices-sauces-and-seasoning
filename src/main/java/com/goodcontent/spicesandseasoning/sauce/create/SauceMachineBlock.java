package com.goodcontent.spicesandseasoning.sauce.create;

import com.simibubi.create.content.kinetics.base.KineticBlock;
import com.simibubi.create.foundation.block.IBE;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;

/** Create-only, facing-aware REAR shaft; never referenced from common paths without Create. */
public final class SauceMachineBlock extends KineticBlock implements IBE<SauceMachineEntity> {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final IntegerProperty STAGE = IntegerProperty.create("stage", 0, 3);
    private final boolean saucer;
    public SauceMachineBlock(Properties properties, boolean saucer) {
        super(properties); this.saucer = saucer;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(STAGE, 0));
    }
    public boolean saucer() { return saucer; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<net.minecraft.world.level.block.Block, BlockState> builder) {
        builder.add(FACING, STAGE);
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }
    @Override public BlockState rotate(BlockState state, Rotation rotation) { return state.setValue(FACING, rotation.rotate(state.getValue(FACING))); }
    @Override public BlockState mirror(BlockState state, Mirror mirror) { return state.rotate(mirror.getRotation(state.getValue(FACING))); }
    @Override public RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
    @Override public Direction.Axis getRotationAxis(BlockState state) { return state.getValue(FACING).getAxis(); }
    @Override protected boolean areStatesKineticallyEquivalent(BlockState oldState, BlockState newState) {
        return oldState.is(newState.getBlock()) && oldState.getValue(FACING) == newState.getValue(FACING);
    }
    @Override public boolean hasShaftTowards(LevelReader level, BlockPos pos, BlockState state, Direction side) {
        return side == state.getValue(FACING).getOpposite();
    }
    @Override public Class<SauceMachineEntity> getBlockEntityClass() { return SauceMachineEntity.class; }
    @Override public BlockEntityType<? extends SauceMachineEntity> getBlockEntityType() {
        return saucer ? SauceMachineContent.SAUCER_ENTITY.get() : SauceMachineContent.MAKER_ENTITY.get();
    }
    @Override public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        return onBlockEntityUse(level, pos, entity -> entity.interact(player, hand));
    }
    @Override public List<ItemStack> getDrops(BlockState state, LootParams.Builder loot) {
        // Loot may be queried either before removal or with the already-salvaged entity after removal.
        if (loot.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof SauceMachineEntity machine
                && machine.hasRecoveryDrop()) return List.of();
        return super.getDrops(state, loot);
    }
    @Override public void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moving) {
        if (!state.is(replacement.getBlock()) && !level.isClientSide) withBlockEntityDo(level, pos, SauceMachineEntity::dropContents);
        super.onRemove(state, level, pos, replacement, moving);
    }
}
