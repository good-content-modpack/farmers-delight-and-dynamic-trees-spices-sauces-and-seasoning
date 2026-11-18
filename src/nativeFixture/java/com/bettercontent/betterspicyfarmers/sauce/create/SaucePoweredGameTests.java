package com.bettercontent.betterspicyfarmers.sauce.create;

import com.bettercontent.betterspicyfarmers.sauce.NativeSauces;
import com.bettercontent.betterspicyfarmers.sauce.SauceBottleItem;
import com.bettercontent.betterspicyfarmers.sauce.SauceContent;
import com.bettercontent.betterspicyfarmers.seasoning.SeasoningNbt;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlock;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Native Create motor→REAR shaft connection; no direct downstream speed assignment. */
@GameTestHolder(SauceContent.MOD)
@PrefixGameTestTemplate(false)
public final class SaucePoweredGameTests {
    public static SauceMachineEntity powered(GameTestHelper h, boolean saucer, int rpm) {
        BlockPos pos=h.absolutePos(new BlockPos(4,2,4));
        var block=saucer ? SauceMachineContent.SAUCER.get() : SauceMachineContent.MAKER.get();
        h.getLevel().setBlock(pos.below(),Blocks.MAGMA_BLOCK.defaultBlockState(),3);
        h.getLevel().setBlock(pos,block.defaultBlockState().setValue(SauceMachineBlock.FACING,Direction.EAST),3);
        BlockPos motorPos=pos.west();
        h.getLevel().setBlock(motorPos,AllBlocks.CREATIVE_MOTOR.getDefaultState()
                .setValue(CreativeMotorBlock.FACING,Direction.EAST),3);
        var motor=(CreativeMotorBlockEntity)h.getLevel().getBlockEntity(motorPos);
        motor.generatedSpeed.setValue(rpm);
        return (SauceMachineEntity)h.getLevel().getBlockEntity(pos);
    }
    @GameTest(templateNamespace="better_spicy_farmers",template="sauce_machine",timeoutTicks=170)
    public static void realMotorSaucerPaysFiveAndRetainsPartial(GameTestHelper h) {
        var saucer=powered(h,true,128);
        h.assertTrue(saucer.setSetting(5),"saved five splash setting");
        ItemStack food=new ItemStack(Items.BREAD);
        food.getOrCreateTag().putString("unrelated","must survive");
        saucer.inventory.setStackInSlot(0,food);
        saucer.inventory.setStackInSlot(2,SauceBottleItem.create(NativeSauces.named("chilli_sauce"),1,1));
        saucer.inventory.setStackInSlot(1,SauceBottleItem.full(NativeSauces.named("chilli_sauce"),3));
        h.runAtTickTime(8,() -> h.assertTrue(Math.abs(saucer.getSpeed())>=16 && saucer.hasNetwork(),
                "actual Create rear shaft receives motor rotation"));
        h.runAtTickTime(60,() -> {
            ItemStack result=saucer.inventory.getStackInSlot(3);
            h.assertTrue(result.is(Items.BREAD) && result.getTag().getString("unrelated").equals("must survive"),
                    "food identity and unrelated NBT preserved");
            h.assertTrue(SeasoningNbt.read(result).orElseThrow().totalMb()==250,"five paid splashes, cap not exceeded");
            h.assertTrue(saucer.inventory.getStackInSlot(4).getCount()==1,"one exhausted physical bottle returns one glass");
            h.assertTrue(SauceBottleItem.read(saucer.inventory.getStackInSlot(2)).orElseThrow().remainingDoses()==1,
                    "one+four rollover retains second partial");
            h.assertTrue(saucer.inventory.getStackInSlot(1).getCount()==2,"two adjacent bottles untouched");
        });
        h.runAtTickTime(90,() -> { h.assertTrue(saucer.inventory.getStackInSlot(3).getCount()==1,"no second free output"); h.succeed(); });
    }
    @GameTest(templateNamespace="better_spicy_farmers",template="sauce_machine",timeoutTicks=60)
    public static void redstoneInhibitsOnlyNewSaucerJob(GameTestHelper h) {
        var saucer=powered(h,true,64);
        // GameTest template setup clears neighboring cells after initial callback. Place
        // the signal in a scheduled native tick BEFORE inserting any paid input.
        h.runAtTickTime(3,() -> {
            h.getLevel().setBlock(saucer.getBlockPos().north(),Blocks.REDSTONE_BLOCK.defaultBlockState(),3);
            h.assertTrue(h.getLevel().getBlockState(saucer.getBlockPos().north()).is(Blocks.REDSTONE_BLOCK)
                    && h.getLevel().hasNeighborSignal(saucer.getBlockPos()),"signal physically powers saucer");
        });
        h.runAtTickTime(4,() -> {
            h.assertTrue(h.getLevel().hasNeighborSignal(saucer.getBlockPos()),"power persists before food insertion");
            saucer.inventory.setStackInSlot(0,new ItemStack(Items.BREAD));
            saucer.inventory.setStackInSlot(1,SauceBottleItem.full(NativeSauces.named("garlic_sauce"),1));
        });
        h.runAtTickTime(20,() -> h.assertTrue(saucer.inventory.getStackInSlot(0).getCount()==1
                && saucer.inventory.getStackInSlot(3).isEmpty(),"strong signal prevents new operation: food="
                +saucer.inventory.getStackInSlot(0)+" out="+saucer.inventory.getStackInSlot(3)
                +" neighbor="+h.getLevel().hasNeighborSignal(saucer.getBlockPos())+" north="
                +h.getLevel().getBlockState(saucer.getBlockPos().north())+" waiting="+saucer.waiting()));
        h.runAtTickTime(21,() -> {
            h.getLevel().setBlock(saucer.getBlockPos().north(),Blocks.AIR.defaultBlockState(),3);
            h.assertTrue(!h.getLevel().hasNeighborSignal(saucer.getBlockPos()),
                    "removing real redstone must release the saucer");
        });
        h.runAtTickTime(48,() -> {
            var output=saucer.inventory.getStackInSlot(3);
            h.assertTrue(SeasoningNbt.read(output).map(d -> d.totalMb()==50).orElse(false),
                    "operation starts once redstone releases: output="+output+" food="+saucer.inventory.getStackInSlot(0)
                    +" bottle="+saucer.inventory.getStackInSlot(1)+" active="+saucer.inventory.getStackInSlot(2)
                    +" signal="+h.getLevel().hasNeighborSignal(saucer.getBlockPos())+" speed="+saucer.getSpeed()
                    +" waiting="+saucer.waiting()+" progress="+saucer.saveWithoutMetadata().getCompound("Job"));
            h.succeed();
        });
    }
}
