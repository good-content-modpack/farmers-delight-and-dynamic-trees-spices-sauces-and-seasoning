package com.bettercontent.betterspicyfarmers.cultivation;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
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
    public final PlantKind kind;
    public SpicePlantBlock(PlantKind kind) {
        super(Properties.copy(Blocks.SWEET_BERRY_BUSH).noCollission().randomTicks());
        this.kind=kind;
        registerDefaultState(stateDefinition.any().setValue(AGE,0).setValue(LEAF_TAKEN,false));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b) { b.add(AGE,LEAF_TAKEN); }
    @Override protected boolean mayPlaceOn(BlockState soil, BlockGetter level, BlockPos pos) {
        return soil.is(BlockTags.DIRT) || soil.is(Blocks.FARMLAND)
            || (kind==PlantKind.BLACK_PEPPER && soil.is(this));
    }
    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        int age=state.getValue(AGE);
        return Block.box(2,0,2,14,Math.min(16,4+age*2),14);
    }
    public boolean eligible(Level level, BlockPos pos) {
        return physicalEligible(level,pos) && SeasonalGrowth.fertile(level,pos,kind.id+"_plant");
    }
    public boolean physicalEligible(LevelReader level, BlockPos pos) {
        boolean moisture=false, support=false, space=false;
        for (Direction d: Direction.Plane.HORIZONTAL) {
            BlockPos p=pos.relative(d);
            if (!level.hasChunkAt(p)) continue;
            BlockState s=level.getBlockState(p);
            moisture |= level.getFluidState(p).is(FluidTags.WATER) || level.getFluidState(p.below()).is(FluidTags.WATER)
                || (s.is(Blocks.FARMLAND) && s.getValue(FarmBlock.MOISTURE)>0);
            support |= s.is(BlockTags.LOGS) || s.is(BlockTags.LEAVES) || s.is(Blocks.SCAFFOLDING) || s.is(BlockTags.FENCES);
            space |= s.isAir() && (level.getBlockState(p.below()).is(BlockTags.DIRT) || level.getBlockState(p.below()).is(Blocks.FARMLAND));
        }
        BlockState soil=level.getBlockState(pos.below());
        moisture |= soil.is(Blocks.FARMLAND) && soil.getValue(FarmBlock.MOISTURE)>0;
        return kind.physical(level.getBiome(pos).value().getBaseTemperature(),level.getMaxLocalRawBrightness(pos),moisture,support,space);
    }
    @Override public void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(AGE)<7 && eligible(level,pos) && random.nextInt(kind.tickOdds)==0) grow(level,pos,state);
    }
    private void grow(ServerLevel level, BlockPos pos, BlockState state) {
        if(!level.getBlockState(pos).equals(state)) return;
        int age=state.getValue(AGE);
        if (age<7) level.setBlock(pos,state.setValue(AGE,age+1),3);
        // A supported pepper vine climbs at most three blocks, never forces another chunk.
        if (kind==PlantKind.BLACK_PEPPER && age==3 && level.isEmptyBlock(pos.above())) {
            int below=0;
            for(int i=1;i<=3 && level.getBlockState(pos.below(i)).is(this);i++) below++;
            if(below<2 && eligible(level,pos.above())) level.setBlock(pos.above(),defaultBlockState(),3);
        }
    }
    @Override public boolean isValidBonemealTarget(LevelReader reader, BlockPos pos, BlockState state, boolean client) {
        return reader instanceof Level level && state.getValue(AGE)<7 && eligible(level,pos);
    }
    @Override public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state) { return eligible(level,pos); }
    @Override public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state) {
        if(eligible(level,pos)) grow(level,pos,state);
    }
    public boolean harvest(Level level, BlockPos pos, BlockState state, boolean uproot) {
        if(!state.is(this) || !level.getBlockState(pos).equals(state)) return false;
        boolean productive=kind!=PlantKind.BLACK_PEPPER || level.getBlockState(pos.below()).is(this);
        HarvestPlan plan=HarvestPlan.choose(kind,state.getValue(AGE),state.getValue(LEAF_TAKEN),uproot,productive);
        if(plan.yields().isEmpty()) return false;
        if(!level.isClientSide) {
            if(plan.remove()) level.setBlock(pos,Blocks.AIR.defaultBlockState(),3);
            else level.setBlock(pos,state.setValue(AGE,plan.nextAge()).setValue(LEAF_TAKEN,plan.leafTaken()),3);
            for(HarvestPlan.Yield yield:plan.yields()) popResource(level,pos,new ItemStack(CultivationContent.item(yield.item()),yield.count()));
        }
        return true;
    }
    @Override public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if(player.getItemInHand(hand).is(net.minecraft.world.item.Items.BONE_MEAL)) return InteractionResult.PASS;
        if(harvest(level,pos,state,player.isShiftKeyDown())) return InteractionResult.sidedSuccess(level.isClientSide);
        if(!level.isClientSide) player.displayClientMessage(net.minecraft.network.chat.Component.translatable("cultivation.better_spicy_farmers.status",state.getValue(AGE),
            net.minecraft.network.chat.Component.translatable(eligible(level,pos)?"cultivation.better_spicy_farmers.growing":"cultivation.better_spicy_farmers.paused"))
            .append(" — ").append(net.minecraft.network.chat.Component.translatable("cultivation.better_spicy_farmers.requirements."+kind.id)),true);
        return InteractionResult.SUCCESS;
    }
    @Override public void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if(kind==PlantKind.SICHUAN_PEPPER && state.getValue(AGE)>=3 && !level.isClientSide && entity.getDeltaMovement().horizontalDistanceSqr()>0.001)
            entity.hurt(level.damageSources().sweetBerryBush(),1.0f);
    }
}
