package com.bettercontent.betterspicyfarmers.sauce.create;

import com.bettercontent.betterspicyfarmers.cultivation.CultivationContent;
import com.bettercontent.betterspicyfarmers.kettle.*;
import com.bettercontent.betterspicyfarmers.sauce.*;
import com.mojang.authlib.GameProfile;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.fluids.pump.*;
import com.simibubi.create.content.kinetics.mixer.MechanicalMixerBlockEntity;
import com.simibubi.create.content.kinetics.motor.*;
import com.simibubi.create.content.logistics.depot.DepotBlockEntity;
import com.simibubi.create.content.processing.basin.*;
import com.simibubi.create.content.processing.burner.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;
import net.minecraftforge.gametest.*;

/** Actual placed Create blocks and normal scheduled ticks. No manual mixer/spout/
 * pipe callbacks, downstream speed assignment, injected recipes or tank transfer loops. */
@GameTestHolder(SauceContent.MOD)
@PrefixGameTestTemplate(false)
public final class SaucePoweredGameTests {
    public record SpoutRig(BlockPos source,BlockPos pump,BlockPos motor,BlockPos spout,BlockPos depot) {}
    private static ServerPlayer player(GameTestHelper helper,BlockPos target) {
        ServerPlayer player=FakePlayerFactory.get(helper.getLevel(),new GameProfile(UUID.randomUUID(),"sauce_powered"));
        player.setGameMode(GameType.SURVIVAL);
        player.setPos(target.getX()+.5,target.getY(),target.getZ()+2.5);
        return player;
    }
    private static void click(GameTestHelper helper,ServerPlayer player,BlockPos target) {
        var hit=new BlockHitResult(Vec3.atCenterOf(target),Direction.UP,target,false);
        helper.assertTrue(player.gameMode.useItemOn(player,helper.getLevel(),player.getMainHandItem(),InteractionHand.MAIN_HAND,hit).consumesAction(),"native block interaction handled at "+target);
    }
    /** Configure the real motor's ordinary scroll-value control, NOT a consumer's speed. */
    private static void motor(GameTestHelper helper,BlockPos pos,Direction facing,int rpm) {
        helper.getLevel().setBlock(pos,AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(CreativeMotorBlock.FACING,facing),3);
        var motor=(CreativeMotorBlockEntity)helper.getLevel().getBlockEntity(pos);
        motor.generatedSpeed.setValue(rpm);
    }
    private static void cog(GameTestHelper helper,BlockPos pos,Direction.Axis axis) {
        helper.getLevel().setBlock(pos,AllBlocks.COGWHEEL.getDefaultState().setValue(BlockStateProperties.AXIS,axis),3);
    }
    private static BlockState pipe(Direction... directions) {
        BlockState pipe=AllBlocks.FLUID_PIPE.getDefaultState();
        // Create's default is not a disconnected pipe. Preserve no accidental
        // open-ended outlets: the native81 retained world proved six open faces
        // at the last segment, diverting finite fluid away from the spout.
        for(Direction direction:Direction.values()) pipe=pipe.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(direction),false);
        for(Direction direction:directions) pipe=pipe.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(direction),true);
        return pipe;
    }
    /** Shared fixture API for the seasoning owner's independent food/dose oracles.
     * Starts with one legitimate finite kettle output tank; everything downstream is
     * transferred by the actual pump/pipe/spout world machinery on normal ticks. */
    public static SpoutRig spoutRig(GameTestHelper helper,String sauceId,int volume) {
        if(volume<=0 || volume>1000) throw new IllegalArgumentException("source volume");
        BlockPos source=helper.absolutePos(new BlockPos(2,4,6));
        BlockPos pump=helper.absolutePos(new BlockPos(6,3,6));
        BlockPos spout=helper.absolutePos(new BlockPos(10,3,6));
        BlockPos depot=spout.below(2),motor=pump.above().west();
        helper.getLevel().setBlock(source,KettleContent.KETTLE.get().defaultBlockState(),3);
        var kettle=(KettleBlockEntity)helper.getLevel().getBlockEntity(source);
        helper.assertTrue(kettle.output.fill(new FluidStack(SauceContent.fluid(sauceId),volume),FluidAction.EXECUTE)==volume,"finite exact source initialized");
        helper.getLevel().setBlock(spout,AllBlocks.SPOUT.getDefaultState(),3);
        helper.getLevel().setBlock(depot,AllBlocks.DEPOT.getDefaultState(),3);
        helper.getLevel().setBlock(source.below(),pipe(Direction.UP,Direction.EAST),3);
        for(int x=3;x<=9;x++) {
            BlockPos p=helper.absolutePos(new BlockPos(x,3,6));
            if(x==6) helper.getLevel().setBlock(p,AllBlocks.MECHANICAL_PUMP.getDefaultState().setValue(PumpBlock.FACING,Direction.EAST),3);
            else helper.getLevel().setBlock(p,pipe(Direction.WEST,Direction.EAST),3);
        }
        // Read actual placed states after all neighbour updates, not the local
        // builder's intended values. These are the states native chunk NBT saves.
        assertPipeFaces(helper,source.below(),Direction.UP,Direction.EAST);
        for(int x=3;x<=9;x++) if(x!=6)
            assertPipeFaces(helper,helper.absolutePos(new BlockPos(x,3,6)),Direction.WEST,Direction.EAST);
        cog(helper,pump.above(),Direction.Axis.X);
        motor(helper,motor,Direction.EAST,-128); // One native cog contact reverses sign into the pump.
        return new SpoutRig(source,pump,motor,spout,depot);
    }
    private static void assertPipeFaces(GameTestHelper helper,BlockPos pos,Direction... expected) {
        BlockState actual=helper.getLevel().getBlockState(pos);
        helper.assertTrue(actual.is(AllBlocks.FLUID_PIPE.get()),"actual native pipe at "+pos+": "+actual);
        for(Direction direction:Direction.values())
            helper.assertTrue(actual.getValue(PipeBlock.PROPERTY_BY_DIRECTION.get(direction))==Arrays.asList(expected).contains(direction),"native pipe face geometry at "+pos+" expected="+Arrays.toString(expected)+", actual="+actual);
    }
    public static ServerPlayer putOnDepot(GameTestHelper helper,SpoutRig rig,ItemStack input) {
        ServerPlayer player=player(helper,rig.depot());
        player.setItemInHand(InteractionHand.MAIN_HAND,input.copy()); click(helper,player,rig.depot());
        helper.assertTrue(player.getMainHandItem().isEmpty(),"depot accepts exactly offered item stack via native interaction");
        return player;
    }
    public static DepotBlockEntity depot(GameTestHelper helper,SpoutRig rig) { return (DepotBlockEntity)helper.getLevel().getBlockEntity(rig.depot()); }
    public static PumpBlockEntity pump(GameTestHelper helper,SpoutRig rig) { return (PumpBlockEntity)helper.getLevel().getBlockEntity(rig.pump()); }
    public static int sourceMb(GameTestHelper helper,SpoutRig rig) { return ((KettleBlockEntity)helper.getLevel().getBlockEntity(rig.source())).output.getFluidAmount(); }
    public static IFluidHandler spoutFluid(GameTestHelper helper,SpoutRig rig) {
        return helper.getLevel().getBlockEntity(rig.spout()).getCapability(ForgeCapabilities.FLUID_HANDLER,Direction.WEST).orElseThrow(IllegalStateException::new);
    }
    public static int spoutMb(GameTestHelper helper,SpoutRig rig) {
        IFluidHandler cap=spoutFluid(helper,rig); int total=0;
        for(int tank=0;tank<cap.getTanks();tank++) total+=cap.getFluidInTank(tank).getAmount();
        return total;
    }
    @GameTest(template="empty",timeoutTicks=1800)
    public static void actualMotorPumpPipesSpoutBottleConserveVolume(GameTestHelper helper) {
        SpoutRig rig=spoutRig(helper,"chilli_sauce",1000);
        putOnDepot(helper,rig,new ItemStack(Items.GLASS_BOTTLE));
        int[] stable={0}; boolean[] moving={false};
        helper.runAtTickTime(400,() -> helper.assertTrue(moving[0],"setup requires actual motor→cog→pump rotation: speed="+pump(helper,rig).getSpeed()+", source="+pump(helper,rig).hasSource()));
        helper.runAtTickTime(1600,() -> helper.assertTrue(depot(helper,rig).getHeldItem().is(SauceContent.bottle("chilli_sauce")) && sourceMb(helper,rig)==0 && spoutMb(helper,rig)==750,"powered pipeline deadline: source="+sourceMb(helper,rig)+", spout="+spoutMb(helper,rig)+", depot="+depot(helper,rig).getHeldItem()));
        helper.onEachTick(() -> {
            var pump=pump(helper,rig);
            if(pump.getSpeed()!=0 && pump.hasSource()) moving[0]=true;
            ItemStack result=depot(helper,rig).getHeldItem();
            if(!result.is(SauceContent.bottle("chilli_sauce")) || sourceMb(helper,rig)!=0) { stable[0]=0; return; }
            var bottle=result.getCapability(ForgeCapabilities.FLUID_HANDLER_ITEM).orElseThrow(IllegalStateException::new);
            helper.assertTrue(moving[0],"real kinetic network powered pump before transfer");
            helper.assertTrue(result.getCount()==1 && bottle.getFluidInTank(0).getFluid()==SauceContent.fluid("chilli_sauce") && bottle.getFluidInTank(0).getAmount()==250,"real spout/depot fills one named250mB bottle");
            helper.assertTrue(spoutMb(helper,rig)==750 && sourceMb(helper,rig)+spoutMb(helper,rig)+bottle.getFluidInTank(0).getAmount()==1000,"finite source→pipe→spout exact total volume");
            helper.assertTrue(((KettleBlockEntity)helper.getLevel().getBlockEntity(rig.source())).input.isEmpty(),"output extraction does not mutate water input");
            if(++stable[0]>=40) helper.succeed();
        });
    }
    @GameTest(template="empty",timeoutTicks=1800)
    public static void actualPoweredMixerConsumesHotSixteenOnce(GameTestHelper helper) {
        BlockPos basinPos=helper.absolutePos(new BlockPos(4,2,4)),burnerPos=basinPos.below(),mixerPos=basinPos.above(2);
        // Captured-blaze fixture state; fuel/heat evolution uses the real survival interaction.
        helper.getLevel().setBlock(burnerPos,AllBlocks.BLAZE_BURNER.getDefaultState().setValue(BlazeBurnerBlock.HEAT_LEVEL,BlazeBurnerBlock.HeatLevel.SMOULDERING),3);
        helper.getLevel().setBlock(basinPos,AllBlocks.BASIN.getDefaultState().setValue(BasinBlock.FACING,Direction.DOWN),3);
        helper.getLevel().setBlock(mixerPos,AllBlocks.MECHANICAL_MIXER.getDefaultState(),3);
        cog(helper,mixerPos.east(),Direction.Axis.Y);
        motor(helper,mixerPos.east().below(),Direction.UP,128);
        var basin=(BasinBlockEntity)helper.getLevel().getBlockEntity(basinPos);
        helper.assertTrue(basin.getInputInventory().insertItem(0,new ItemStack(CultivationContent.item("chilli"),15),false).isEmpty(),"fifteen chilli prepared before hot threshold");
        helper.assertTrue(basin.inputTank.getPrimaryHandler().fill(new FluidStack(Fluids.WATER,1000),FluidAction.EXECUTE)==1000,"finite1000 water input");
        // Select the actual loaded hot recipe with the basin's ordinary fluid filter:
        // otherwise fifteen chilli correctly match the separate four-chilli mild recipe.
        basin.getFilter().setFilter(new ItemStack(SauceContent.bucket("hot_chilli_sauce")));
        ServerPlayer player=player(helper,burnerPos);
        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.COAL)); click(helper,player,burnerPos);
        helper.assertTrue(player.getMainHandItem().isEmpty(),"native burner consumes fuel item");
        var burner=(BlazeBurnerBlockEntity)helper.getLevel().getBlockEntity(burnerPos);
        helper.assertTrue(burner.getRemainingBurnTime()>0 && burner.getHeatLevelFromBlock().isAtLeast(BlazeBurnerBlock.HeatLevel.KINDLED),"native fuel actually heats burner");
        helper.runAtTickTime(100,() -> {
            var mixer=(MechanicalMixerBlockEntity)helper.getLevel().getBlockEntity(mixerPos);
            helper.assertTrue(mixer.getSpeed()!=0 && mixer.hasSource(),"placed motor/cog network genuinely rotates mixer");
            helper.assertTrue(basin.getInputInventory().getStackInSlot(0).getCount()==15 && basin.inputTank.getPrimaryHandler().getFluidAmount()==1000 && outputMb(basin,"hot_chilli_sauce")==0,"fifteen cannot start selected hot16 recipe on real mixer ticks");
            helper.assertTrue(basin.getInputInventory().insertItem(0,new ItemStack(CultivationContent.item("chilli")),false).isEmpty(),"sixteenth ingredient inserted normally");
        });
        int[] stable={0};
        helper.runAtTickTime(1600,() -> helper.assertTrue(outputMb(basin,"hot_chilli_sauce")==1000,"powered mixer deadline: speed="+((MechanicalMixerBlockEntity)helper.getLevel().getBlockEntity(mixerPos)).getSpeed()+", chilli="+basin.getInputInventory().getStackInSlot(0).getCount()+", water="+basin.inputTank.getPrimaryHandler().getFluidAmount()+", hot="+outputMb(basin,"hot_chilli_sauce")));
        helper.onEachTick(() -> {
            if(outputMb(basin,"hot_chilli_sauce")!=1000) return;
            helper.assertTrue(basin.getInputInventory().getStackInSlot(0).isEmpty() && basin.inputTank.getPrimaryHandler().isEmpty(),"actual mixer transaction consumes16 roots plus1000 water");
            helper.assertTrue(outputMb(basin,"chilli_sauce")==0,"no alternate-strength same-batch substitution");
            if(++stable[0]>=40) helper.succeed();
        });
    }
    private static int outputMb(BasinBlockEntity basin,String id) {
        var output=basin.getTanks().getSecond().getCapability().orElseThrow(IllegalStateException::new); int amount=0;
        for(int i=0;i<output.getTanks();i++) if(output.getFluidInTank(i).getFluid()==SauceContent.fluid(id)) amount+=output.getFluidInTank(i).getAmount();
        return amount;
    }
}
