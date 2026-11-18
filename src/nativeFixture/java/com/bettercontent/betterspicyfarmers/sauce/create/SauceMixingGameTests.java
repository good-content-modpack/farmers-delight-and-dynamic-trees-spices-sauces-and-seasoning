package com.bettercontent.betterspicyfarmers.sauce.create;

import com.bettercontent.betterspicyfarmers.cultivation.CultivationContent;
import com.bettercontent.betterspicyfarmers.sauce.NativeSauces;
import com.bettercontent.betterspicyfarmers.sauce.SauceBottleItem;
import com.bettercontent.betterspicyfarmers.sauce.SauceContent;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Native maker selection, hopper port and real kinetic production. */
@GameTestHolder(SauceContent.MOD)
@PrefixGameTestTemplate(false)
public final class SauceMixingGameTests {
    @GameTest(templateNamespace="better_spicy_farmers",template="sauce_machine",timeoutTicks=650)
    public static void realMotorMakerYieldAndHeatPause(GameTestHelper h) {
        var maker=SaucePoweredGameTests.powered(h,false,-128);
        var chilli=new ResourceLocation("better_spicy_farmers","chilli");
        var garlic=new ResourceLocation("better_spicy_farmers","garlic");
        h.assertTrue(maker.configure(List.of(new SauceMachineEntity.Selection(chilli,4),
                new SauceMachineEntity.Selection(garlic,1))),"two exact saved selections");
        var top=maker.getCapability(ForgeCapabilities.ITEM_HANDLER,Direction.UP).orElseThrow(IllegalStateException::new);
        h.assertTrue(top.insertItem(0,new ItemStack(CultivationContent.item("chilli"),64),false).isEmpty(),
                "one root may flood only its assigned buffer");
        h.assertTrue(top.insertItem(1,new ItemStack(CultivationContent.item("chilli"),64),true).getCount()==64,
                "other recipe buffer remains available under imbalanced feed");
        h.assertTrue(top.insertItem(1,new ItemStack(CultivationContent.item("garlic")),false).isEmpty(),
                "second saved selection can still arrive");
        h.assertTrue(maker.getCapability(ForgeCapabilities.ITEM_HANDLER,Direction.EAST).orElseThrow(IllegalStateException::new)
                .insertItem(0,new ItemStack(Items.GLASS_BOTTLE,4),false).isEmpty(),"side inserts only glass");
        h.assertTrue(maker.getCapability(ForgeCapabilities.FLUID_HANDLER,Direction.EAST).orElseThrow(IllegalStateException::new)
                .fill(new FluidStack(Fluids.WATER,1000),FluidAction.EXECUTE)==1000,"horizontal plain water accepted");
        h.runAtTickTime(10,() -> {
            h.assertTrue(maker.batch()!=null && maker.water.isEmpty(),"all exact costs captured at start");
            h.assertTrue(Math.abs(maker.getSpeed())>=16 && maker.hasNetwork(),"real reversed Create network powers maker");
        });
        h.runAtTickTime(100,() -> {
            h.assertTrue(maker.batch()!=null && maker.batch().progress()>0,"native work advanced at128RPM: batch="
                    +(maker.batch()==null ? "none" : maker.batch().progress())+" output="+maker.inventory.getStackInSlot(7)
                    +" speed="+maker.getSpeed()+" waiting="+maker.waiting());
            h.assertTrue(maker.configure(List.of(new SauceMachineEntity.Selection(chilli,16))),
                    "editing future recipe does not alter active paid batch");
            h.getLevel().setBlock(maker.getBlockPos().below(),net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(),3);
        });
        int[] pause={0};
        h.runAtTickTime(110,() -> pause[0]=maker.batch().progress());
        h.runAtTickTime(140,() -> {
            h.assertTrue(maker.batch().progress()==pause[0],"heat loss pauses without refund/dupe");
            h.getLevel().setBlock(maker.getBlockPos().below(),net.minecraft.world.level.block.Blocks.MAGMA_BLOCK.defaultBlockState(),3);
        });
        h.runAtTickTime(120,() -> h.assertTrue(maker.batch()!=null && maker.batch().composition().roots().size()==2,
                "active composition captured before ghost edit"));
        h.runAtTickTime(365,() -> {
            ItemStack result=maker.inventory.getStackInSlot(7);
            h.assertTrue(result.getCount()==4 && SauceBottleItem.read(result).orElseThrow().remainingDoses()==5,
                    "one native batch transfers exactly four full bottles");
            h.assertTrue(SauceBottleItem.read(result).orElseThrow().composition().equals(
                    NativeSauces.named("ginger_garlic_sauce")) == false,"captured actual four chilli + one garlic, not unrelated template");
            h.assertTrue(maker.inventory.getStackInSlot(0).getCount()==60,"surplus ingredient never paid twice");
            h.succeed();
        });
    }
}
