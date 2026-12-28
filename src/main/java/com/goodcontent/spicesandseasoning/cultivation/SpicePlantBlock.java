package com.goodcontent.spicesandseasoning.cultivation;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class SpicePlantBlock extends BushBlock implements BonemealableBlock {
    public static final IntegerProperty AGE = IntegerProperty.create("age",0,7);
    public static final BooleanProperty LEAF_TAKEN = BooleanProperty.create("leaf_taken");
    private static final int MAX_VINE_HEIGHT = 3;
    public final PlantKind kind;
    public SpicePlantBlock(PlantKind kind) {
        super(Properties.copy(Blocks.SWEET_BERRY_BUSH).noCollission().randomTicks());
        this.kind=kind;
        registerDefaultState(stateDefinition.any().setValue(AGE,0).setValue(LEAF_TAKEN,false));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b) { b.add(AGE,LEAF_TAKEN); }
    static boolean rootSoil(BlockState soil) { return soil.is(BlockTags.DIRT) || soil.is(Blocks.FARMLAND); }
    @Override protected boolean mayPlaceOn(BlockState soil, BlockGetter level, BlockPos pos) {
        return rootSoil(soil) || (kind==PlantKind.BLACK_PEPPER && soil.is(this));
    }
    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        int age=state.getValue(AGE);
        return Block.box(2,0,2,14,Math.min(16,4+age*2),14);
    }
    public boolean eligible(Level level, BlockPos pos) {
        return physicalEligible(level,pos) && SeasonalGrowth.fertile(level,pos,kind.id+"_plant");
    }
    public boolean physicalEligible(LevelReader level, BlockPos pos) {
        return physicalEligible(level,pos,level.getMaxLocalRawBrightness(pos));
    }
    boolean physicalEligible(LevelReader level, BlockPos pos, int observedLight) {
        boolean moisture=false, support=false, space=false;
        for (Direction d: Direction.Plane.HORIZONTAL) {
            BlockPos p=pos.relative(d);
            if (!level.hasChunkAt(p)) continue;
            BlockState s=level.getBlockState(p);
            moisture |= wetNeighbor(level,p,s);
            support |= s.is(BlockTags.LOGS) || s.is(BlockTags.LEAVES) || s.is(Blocks.SCAFFOLDING) || s.is(BlockTags.FENCES);
            space |= s.isAir() && (level.getBlockState(p.below()).is(BlockTags.DIRT) || level.getBlockState(p.below()).is(Blocks.FARMLAND));
        }
        moisture |= hydrated(level.getBlockState(pos.below()));
        if (!moisture && kind==PlantKind.BLACK_PEPPER) {
            int below = vineBelow(level,pos);
            if (below > 0 && below < MAX_VINE_HEIGHT) {
                BlockPos root = pos.below(below);
                moisture = hydrated(level.getBlockState(root.below()));
                for (Direction face : Direction.Plane.HORIZONTAL) {
                    if (moisture) break;
                    BlockPos neighbor = root.relative(face);
                    if (level.hasChunkAt(neighbor)) moisture = wetNeighbor(level,neighbor,level.getBlockState(neighbor));
                }
            }
        }
        return kind.physical(level.getBiome(pos).value().getBaseTemperature(),observedLight,moisture,support,space);
    }
    private static boolean hydrated(BlockState state) {
        return state.is(Blocks.FARMLAND) && state.getValue(FarmBlock.MOISTURE)>0;
    }
    private static boolean wetNeighbor(LevelReader level, BlockPos pos, BlockState state) {
        return level.getFluidState(pos).is(FluidTags.WATER) || level.getFluidState(pos.below()).is(FluidTags.WATER) || hydrated(state);
    }
    private int vineBelow(LevelReader level, BlockPos pos) {
        int below = 0;
        while (below < MAX_VINE_HEIGHT && pos.getY()-below > level.getMinBuildHeight()
                && level.getBlockState(pos.below(below+1)).is(this)) below++;
        return below;
    }
    private boolean extensionSite(Level level, BlockPos pos, int age) {
        return kind==PlantKind.BLACK_PEPPER && age>=3 && !level.isOutsideBuildHeight(pos.above())
                && level.isEmptyBlock(pos.above()) && vineBelow(level,pos) < MAX_VINE_HEIGHT-1;
    }
    @Override public void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        int age = state.getValue(AGE);
        if ((age<7 || extensionSite(level,pos,age)) && eligible(level,pos) && random.nextInt(kind.tickOdds)==0) grow(level,pos,state);
    }
    private void grow(ServerLevel level, BlockPos pos, BlockState state) {
        if (level.getBlockState(pos)!=state) return;
        int age=state.getValue(AGE);
        if (age<7) {
            BlockState next = state.setValue(AGE,age+1);
            if (!level.setBlock(pos,next,3) || level.getBlockState(pos)!=next) return;
        }
        // Age-three and older stems retry when support/water arrives or an upper stem is removed.
        if (extensionSite(level,pos,age) && eligible(level,pos.above())) level.setBlock(pos.above(),defaultBlockState(),3);
    }
    @Override public boolean isValidBonemealTarget(LevelReader reader, BlockPos pos, BlockState state, boolean client) {
        return reader instanceof Level level && eligible(level,pos)
                && (state.getValue(AGE)<7 || extensionSite(level,pos,state.getValue(AGE)) && eligible(level,pos.above()));
    }
    @Override public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state) {
        return isValidBonemealTarget(level,pos,state,level.isClientSide);
    }
    @Override public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state) {
        if(isValidBonemealTarget(level,pos,state,false)) grow(level,pos,state);
    }
    public boolean harvest(Level level, BlockPos pos, BlockState state, boolean uproot) {
        if(!state.is(this) || !level.getBlockState(pos).equals(state)) return false;
        boolean productive=kind!=PlantKind.BLACK_PEPPER || level.getBlockState(pos.below()).is(this);
        HarvestPlan plan=HarvestPlan.choose(kind,state.getValue(AGE),state.getValue(LEAF_TAKEN),uproot,productive);
        if(level.isClientSide) return !plan.yields().isEmpty();
        BlockState next = plan.remove() ? Blocks.AIR.defaultBlockState()
                : state.setValue(AGE,plan.nextAge()).setValue(LEAF_TAKEN,plan.leafTaken());
        return plan.commit(() -> level.setBlock(pos,next,3) && !level.getBlockState(pos).equals(state),
                yield -> popResource(level,pos,new ItemStack(CultivationContent.item(yield.item()),yield.count())));
    }
    @Override public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if(player.getItemInHand(hand).is(net.minecraft.world.item.Items.BONE_MEAL)) return InteractionResult.PASS;
        if(harvest(level,pos,state,player.isShiftKeyDown())) return InteractionResult.sidedSuccess(level.isClientSide);
        if(!level.isClientSide) player.displayClientMessage(net.minecraft.network.chat.Component.translatable("cultivation.spices_and_seasoning.status",state.getValue(AGE),
            net.minecraft.network.chat.Component.translatable(eligible(level,pos)?"cultivation.spices_and_seasoning.growing":"cultivation.spices_and_seasoning.paused"))
            .append(" — ").append(net.minecraft.network.chat.Component.translatable("cultivation.spices_and_seasoning.requirements."+kind.id)),true);
        return InteractionResult.SUCCESS;
    }
    @Override public void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if(kind==PlantKind.SICHUAN_PEPPER && state.getValue(AGE)>=3 && !level.isClientSide
                && entity instanceof LivingEntity living && living.getDeltaMovement().horizontalDistanceSqr()>0.001)
            living.hurt(level.damageSources().sweetBerryBush(),1.0f);
    }
}
