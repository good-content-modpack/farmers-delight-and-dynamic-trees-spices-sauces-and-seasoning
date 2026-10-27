package com.bettercontent.betterspicyfarmers.kettle;

import com.bettercontent.betterspicyfarmers.cultivation.CultivationContent;
import com.bettercontent.betterspicyfarmers.sauce.*;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;
import net.minecraftforge.gametest.*;

/** Real block/player interactions supplement, never replace, the older accounting tests. */
@GameTestHolder(SauceContent.MOD)
@PrefixGameTestTemplate(false)
public final class KettleWorldGameTests {
    private static KettleBlockEntity kettle(GameTestHelper helper) {
        BlockPos pos=helper.absolutePos(new BlockPos(4,2,4));
        helper.getLevel().setBlock(pos.below(),Blocks.MAGMA_BLOCK.defaultBlockState(),3);
        helper.getLevel().setBlock(pos,KettleContent.KETTLE.get().defaultBlockState(),3);
        return (KettleBlockEntity)helper.getLevel().getBlockEntity(pos);
    }
    private static ServerPlayer player(GameTestHelper helper,BlockPos kettle) {
        ServerPlayer player=FakePlayerFactory.get(helper.getLevel(),new GameProfile(UUID.randomUUID(),"kettle_native"));
        player.setGameMode(GameType.SURVIVAL);
        player.setPos(kettle.getX()+.5,kettle.getY(),kettle.getZ()+2.5);
        return player;
    }
    private static void click(GameTestHelper helper,ServerPlayer player,BlockPos pos) {
        var hit=new BlockHitResult(Vec3.atCenterOf(pos),Direction.UP,pos,false);
        helper.assertTrue(player.gameMode.useItemOn(player,helper.getLevel(),player.getMainHandItem(),InteractionHand.MAIN_HAND,hit).consumesAction(),"native block interaction handled");
    }
    private static void partialContents(KettleBlockEntity kettle) {
        ItemStack roots=new ItemStack(CultivationContent.item("chilli"),4);
        roots.setHoverName(Component.literal("native recovery witness"));
        roots.getOrCreateTag().putInt("RecoveryWitness",117);
        kettle.ingredients.insertItem(0,roots,false);
        kettle.input.fill(new FluidStack(Fluids.WATER,625),FluidAction.EXECUTE);
        kettle.output.fill(new FluidStack(SauceContent.fluid("wasabi_sauce"),150),FluidAction.EXECUTE);
    }
    private static void recovered(GameTestHelper helper,BlockPos pos,int expectedKettle) {
        int roots=0,water=0,sauce=0,kettles=0,flasks=0;
        for(ItemEntity entity:helper.getLevel().getEntitiesOfClass(ItemEntity.class,new AABB(pos).inflate(3))) {
            ItemStack stack=entity.getItem();
            if(stack.is(CultivationContent.item("chilli"))) {
                roots+=stack.getCount();
                helper.assertTrue(stack.hasCustomHoverName() && stack.getTag()!=null && stack.getTag().getInt("RecoveryWitness")==117,"break preserves unrelated ingredient metadata");
            }
            if(stack.is(KettleContent.KETTLE_ITEM.get())) kettles+=stack.getCount();
            if(stack.is(KettleContent.RECOVERY.get())) {
                flasks+=stack.getCount();
                var cap=stack.getCapability(ForgeCapabilities.FLUID_HANDLER_ITEM).orElseThrow(IllegalStateException::new);
                FluidStack simulated=cap.drain(1000,FluidAction.SIMULATE);
                helper.assertTrue(cap.getFluidInTank(0).getAmount()==simulated.getAmount(),"recovery container simulation nonmutating");
                if(simulated.getFluid()==Fluids.WATER) water+=simulated.getAmount();
                else if(simulated.getFluid()==SauceContent.fluid("wasabi_sauce")) sauce+=simulated.getAmount();
                else helper.fail("unexpected recoverable fluid");
            }
        }
        helper.assertTrue(roots==4 && water==625 && sauce==150 && kettles==expectedKettle && flasks==2,"actual block removal exact item/partial-fluid drops (roots="+roots+", water="+water+", sauce="+sauce+", kettles="+kettles+", flasks="+flasks+")");
    }
    @GameTest(template="empty",timeoutTicks=30)
    public static void actualSurvivalBreakRecoversExactPartialFluids(GameTestHelper helper) {
        KettleBlockEntity kettle=kettle(helper); partialContents(kettle);
        BlockPos pos=kettle.getBlockPos();
        var oldItem=kettle.getCapability(ForgeCapabilities.ITEM_HANDLER,Direction.UP);
        var oldFluid=kettle.getCapability(ForgeCapabilities.FLUID_HANDLER,Direction.DOWN);
        helper.assertTrue(oldItem.isPresent() && oldFluid.isPresent(),"live capabilities before break");
        ServerPlayer player=player(helper,pos);
        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.DIAMOND_PICKAXE));
        helper.assertTrue(player.hasCorrectToolForDrops(helper.getLevel().getBlockState(pos)),"native diamond pickaxe is a correct harvest tool for kettle");
        helper.assertTrue(player.gameMode.destroyBlock(pos),"native survival game-mode break succeeds");
        helper.assertTrue(helper.getLevel().getBlockState(pos).isAir() && helper.getLevel().getBlockEntity(pos)==null && !oldItem.isPresent() && !oldFluid.isPresent(),"first native break removes kettle and entity and invalidates both old capabilities at "+pos);
        recovered(helper,pos,1);
        // Pinned Forge destroyBlock returns true on the ordinary attempt path,
        // including AIR. Its boolean is not a removed-block count. Invoke the real
        // second attempt and assert its world/capability/drop effects instead.
        player.gameMode.destroyBlock(pos);
        helper.assertTrue(helper.getLevel().getBlockState(pos).isAir() && helper.getLevel().getBlockEntity(pos)==null && !oldItem.isPresent() && !oldFluid.isPresent(),"second native break leaves AIR/no entity and old capabilities invalid at "+pos);
        recovered(helper,pos,1);
        helper.runAfterDelay(10,() -> { recovered(helper,pos,1); helper.succeed(); });
    }
    @GameTest(template="empty",timeoutTicks=20)
    public static void actualReplacementRecoversWithoutDuplicateBlockLoot(GameTestHelper helper) {
        KettleBlockEntity kettle=kettle(helper); partialContents(kettle); BlockPos pos=kettle.getBlockPos();
        helper.getLevel().setBlock(pos,Blocks.STONE.defaultBlockState(),3);
        recovered(helper,pos,0);
        helper.runAfterDelay(5,() -> { recovered(helper,pos,0); helper.succeed(); });
    }
    @GameTest(template="empty",timeoutTicks=20)
    public static void nativeManualBucketBottleAndSidedTransfers(GameTestHelper helper) {
        KettleBlockEntity kettle=kettle(helper); BlockPos pos=kettle.getBlockPos(); ServerPlayer player=player(helper,pos);
        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.WATER_BUCKET)); click(helper,player,pos);
        helper.assertTrue(kettle.input.getFluidAmount()==1000 && player.getMainHandItem().is(Items.BUCKET),"actual bucket interaction deposits1000 once and returns bucket");
        for(Direction side:Direction.values()) {
            var handler=kettle.getCapability(ForgeCapabilities.FLUID_HANDLER,side).orElseThrow(IllegalStateException::new);
            helper.assertTrue(handler.fill(new FluidStack(SauceContent.fluid("garlic_sauce"),100),FluidAction.EXECUTE)==0,"sauce cannot enter input port "+side);
            helper.assertTrue(handler.drain(100,FluidAction.SIMULATE).isEmpty(),"empty output/input cannot be extracted "+side);
        }
        helper.assertTrue(kettle.input.getFluidAmount()==1000,"rejected side operations preserve input");
        kettle.output.fill(new FluidStack(SauceContent.fluid("chilli_sauce"),1000),FluidAction.EXECUTE);
        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.GLASS_BOTTLE)); click(helper,player,pos);
        var bottle=player.getMainHandItem().getCapability(ForgeCapabilities.FLUID_HANDLER_ITEM).orElseThrow(IllegalStateException::new);
        helper.assertTrue(player.getMainHandItem().is(SauceContent.bottle("chilli_sauce")) && bottle.getFluidInTank(0).getAmount()==250 && kettle.output.getFluidAmount()==750,"native bottle interaction extracts250 not1000");
        var bottom=kettle.getCapability(ForgeCapabilities.FLUID_HANDLER,Direction.DOWN).orElseThrow(IllegalStateException::new);
        helper.assertTrue(bottom.drain(new FluidStack(SauceContent.fluid("garlic_sauce"),250),FluidAction.EXECUTE).isEmpty(),"mismatched sauce cannot drain");
        helper.assertTrue(bottom.drain(50,FluidAction.SIMULATE).getAmount()==50 && kettle.output.getFluidAmount()==750,"pipe-facing simulation exact and nonmutating");
        FluidStack drained=bottom.drain(50,FluidAction.EXECUTE);
        helper.assertTrue(drained.getAmount()==50 && drained.getFluid()==SauceContent.fluid("chilli_sauce") && kettle.output.getFluidAmount()==700,"pipe-facing execute exact named volume");
        helper.succeed();
    }
    private static void aim(ServerPlayer player,Vec3 target) {
        Vec3 delta=target.subtract(player.getEyePosition());
        player.setYRot((float)Math.toDegrees(Math.atan2(-delta.x,delta.z)));
        player.setXRot((float)-Math.toDegrees(Math.atan2(delta.y,Math.sqrt(delta.x*delta.x+delta.z*delta.z))));
    }
    private static void bucketUse(GameTestHelper helper,ServerPlayer player,Vec3 target) {
        aim(player,target);
        helper.assertTrue(player.gameMode.useItem(player,helper.getLevel(),player.getMainHandItem(),InteractionHand.MAIN_HAND).consumesAction(),"actual bucket item raytrace/use succeeds");
    }
    private static void namedSauceSource(GameTestHelper helper,BlockPos pos,String phase) {
        var fluid=helper.getLevel().getFluidState(pos);
        helper.assertTrue(fluid.isSource() && fluid.getType()==SauceContent.fluid("chilli_sauce"),phase+" named sauce source at "+pos+", block="+helper.getLevel().getBlockState(pos)+", fluid="+fluid);
    }
    @GameTest(template="empty",timeoutTicks=150)
    public static void nativeSauceBucketPlacementPickupAndFiniteSources(GameTestHelper helper) {
        BlockPos first=helper.absolutePos(new BlockPos(4,2,4));
        // Three interior cells, sealed against downhill escape and falling terrain.
        // Native81 left GRAVEL at both original source cells: that was not evidence
        // of source conversion. All setup remains ordinary public block placement.
        for(int x=-1;x<=3;x++) for(int z=-1;z<=1;z++) for(int y=-1;y<=3;y++) {
            boolean shell=y==-1 || y==3 || x==-1 || x==3 || z==-1 || z==1;
            helper.getLevel().setBlock(first.offset(x,y,z),(shell?Blocks.STONE:Blocks.AIR).defaultBlockState(),3);
        }
        ServerPlayer player=player(helper,first);
        player.setPos(first.getX()+.5,first.getY(),first.getZ()+.5);
        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(SauceContent.bucket("chilli_sauce")));
        bucketUse(helper,player,Vec3.atBottomCenterOf(first));
        helper.assertTrue(player.getMainHandItem().is(Items.BUCKET) && helper.getLevel().getFluidState(first).isSource() && helper.getLevel().getFluidState(first).getType()==SauceContent.fluid("chilli_sauce"),"bucket places one named source and returns empty bucket");
        bucketUse(helper,player,Vec3.atCenterOf(first));
        helper.assertTrue(player.getMainHandItem().is(SauceContent.bucket("chilli_sauce")) && helper.getLevel().getFluidState(first).isEmpty(),"actual bucket pickup restores same named1000mB container and removes source");
        bucketUse(helper,player,Vec3.atBottomCenterOf(first));
        helper.assertTrue(player.getMainHandItem().is(Items.BUCKET),"native repour returns empty bucket");
        namedSauceSource(helper,first,"immediately after native repour");
        BlockPos second=first.east(2);
        player.setPos(second.getX()+.5,second.getY(),second.getZ()+.5);
        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(SauceContent.bucket("chilli_sauce")));
        bucketUse(helper,player,Vec3.atBottomCenterOf(second));
        helper.assertTrue(player.getMainHandItem().is(Items.BUCKET),"native second placement returns empty bucket");
        namedSauceSource(helper,second,"immediately after native second placement");
        namedSauceSource(helper,first,"first source still present after native second placement");
        helper.runAfterDelay(100,() -> {
            namedSauceSource(helper,first,"after100 ordinary ticks, original first");
            namedSauceSource(helper,second,"after100 ordinary ticks, original second");
            BlockPos middle=first.east(); var center=helper.getLevel().getFluidState(middle);
            helper.assertTrue(!center.isEmpty() && center.getType().isSame(SauceContent.fluid("chilli_sauce")) && !center.isSource(),"two adjacent named sauce sources flow but never synthesize an infinite third source at "+middle+", block="+helper.getLevel().getBlockState(middle)+", fluid="+center+", originalSources="+first+","+second);
            helper.succeed();
        });
    }
    @GameTest(template="empty",timeoutTicks=1400)
    public static void nativeColdPauseThenSingleAtomicCommit(GameTestHelper helper) {
        KettleBlockEntity kettle=kettle(helper);
        kettle.ingredients.insertItem(0,new ItemStack(CultivationContent.item("chilli"),4),false);
        kettle.input.fill(new FluidStack(Fluids.WATER,1000),FluidAction.EXECUTE);
        helper.runAtTickTime(400,() -> {
            int progress=kettle.data.get(0);
            helper.assertTrue(progress>350 && progress<450 && kettle.output.isEmpty(),"real heat makes bounded native progress");
            helper.getLevel().setBlock(kettle.getBlockPos().below(),Blocks.STONE.defaultBlockState(),3);
            helper.runAfterDelay(80,() -> {
                helper.assertTrue(kettle.data.get(0)==progress && kettle.input.getFluidAmount()==1000 && kettle.ingredients.getStackInSlot(0).getCount()==4,"cold interval neither consumes nor advances");
                helper.getLevel().setBlock(kettle.getBlockPos().below(),Blocks.MAGMA_BLOCK.defaultBlockState(),3);
            });
        });
        helper.runAtTickTime(1270,() -> helper.assertTrue(kettle.output.isEmpty() && kettle.input.getFluidAmount()==1000,"paused interval is not counted as heating"));
        helper.runAtTickTime(1300,() -> {
            helper.assertTrue(kettle.output.getFluidAmount()==1000 && kettle.input.isEmpty() && kettle.ingredients.getStackInSlot(0).isEmpty(),"one atomic full batch after1200 heated ticks");
            helper.runAfterDelay(40,() -> { helper.assertTrue(kettle.output.getFluidAmount()==1000 && kettle.input.isEmpty() && kettle.ingredients.getStackInSlot(0).isEmpty(),"40stable ticks no repeated commit"); helper.succeed(); });
        });
    }
}
