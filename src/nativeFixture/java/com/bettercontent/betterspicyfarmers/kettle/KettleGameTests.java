package com.bettercontent.betterspicyfarmers.kettle;

import com.bettercontent.betterspicyfarmers.cultivation.CultivationContent;
import com.bettercontent.betterspicyfarmers.sauce.*;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fluids.*;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;
import net.minecraftforge.gametest.*;

/** Nonshipping native fixtures. They use real scheduled BE ticks and actual Forge capabilities. */
@GameTestHolder(SauceContent.MOD)
@PrefixGameTestTemplate(false)
public final class KettleGameTests {
    private static KettleBlockEntity setup(GameTestHelper helper) {
        BlockPos p=helper.absolutePos(new BlockPos(1,2,1));
        helper.getLevel().setBlock(p.below(),Blocks.MAGMA_BLOCK.defaultBlockState(),3);
        helper.getLevel().setBlock(p,KettleContent.KETTLE.get().defaultBlockState(),3);
        KettleBlockEntity kettle=(KettleBlockEntity)helper.getLevel().getBlockEntity(p);
        kettle.ingredients.setStackInSlot(0,new ItemStack(CultivationContent.item("chilli"),4));
        kettle.input.fill(new FluidStack(Fluids.WATER,1000),FluidAction.EXECUTE);
        return kettle;
    }
    @GameTest(template="empty",timeoutTicks=10)
    public static void partialBottleExactDose(GameTestHelper helper) {
        for(String id:com.bettercontent.betterspicyfarmers.api.SpiceCatalog.sauces().keySet()) {
            ItemStack bottle=SauceBottleItem.create(id,250);
            var cap=bottle.getCapability(ForgeCapabilities.FLUID_HANDLER_ITEM).orElseThrow(IllegalStateException::new);
            helper.assertTrue(cap.drain(50,FluidAction.SIMULATE).getAmount()==50,"simulated dose");
            helper.assertTrue(cap.getFluidInTank(0).getAmount()==250,"simulation unchanged");
            for(int i=0;i<5;i++) helper.assertTrue(cap.drain(50,FluidAction.EXECUTE).getAmount()==50,"exact dose");
            helper.assertTrue(cap.getContainer().is(Items.GLASS_BOTTLE),"one empty glass return");
            helper.assertTrue(cap.drain(50,FluidAction.EXECUTE).isEmpty(),"empty cannot refill itself");
            helper.assertTrue(cap.fill(new FluidStack(SauceContent.fluid(id),50),FluidAction.EXECUTE)==0,"stale swapped handler rejects refill");
        }
        helper.succeed();
    }
    @GameTest(template="empty",timeoutTicks=1230)
    public static void nativeHeatAndAtomicCompletion(GameTestHelper helper) {
        KettleBlockEntity kettle=setup(helper);
        helper.runAtTickTime(1190,() -> {
            helper.assertTrue(kettle.output.isEmpty(),"no early sauce");
            helper.assertTrue(kettle.input.getFluidAmount()==1000,"water unconsumed until completion");
            helper.assertTrue(kettle.ingredients.getStackInSlot(0).getCount()==4,"ingredients unconsumed until completion");
        });
        helper.runAtTickTime(1210,() -> {
            helper.assertTrue(kettle.output.getFluidAmount()==1000,"full batch output");
            helper.assertTrue(kettle.input.isEmpty() && kettle.ingredients.getStackInSlot(0).isEmpty(),"atomic costs");
            helper.assertTrue(kettle.output.getFluid().getFluid()==SauceContent.fluid("chilli_sauce"),"named fluid"); helper.succeed();
        });
    }
    @GameTest(template="empty",timeoutTicks=1230)
    public static void preparedFormsConserveCanonicalBatch(GameTestHelper helper) {
        KettleBlockEntity kettle=setup(helper);
        ItemStack halves=new ItemStack(CultivationContent.item("chopped_chilli"),2);
        helper.assertTrue(kettle.ingredients.isItemValid(1,halves),"canonical prepared half admitted");
        helper.assertTrue(!kettle.ingredients.isItemValid(1,new ItemStack(Items.CARROT)),"unknown culinary item rejected");
        kettle.ingredients.setStackInSlot(0,new ItemStack(CultivationContent.item("chilli"),3));
        kettle.ingredients.setStackInSlot(1,halves);
        for(var profile:com.bettercontent.betterspicyfarmers.api.SpiceCatalog.preparations().entrySet()) {
            var key=new net.minecraft.resources.ResourceLocation(profile.getKey());
            if(net.minecraftforge.registries.ForgeRegistries.ITEMS.containsKey(key))
                helper.assertTrue(kettle.ingredients.isItemValid(2,new ItemStack(net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(key))),"registered typed legacy/prepared alias admitted: "+key);
        }
        helper.runAtTickTime(1210,() -> {
            helper.assertTrue(kettle.output.getFluidAmount()==1000 && kettle.output.getFluid().getFluid()==SauceContent.fluid("chilli_sauce"),"three roots plus two halves produce fixed canonical sauce");
            helper.assertTrue(kettle.ingredients.getStackInSlot(0).isEmpty() && kettle.ingredients.getStackInSlot(1).isEmpty(),"consumes exactly three roots and two halves");
            helper.succeed();
        });
    }
    @GameTest(template="empty",timeoutTicks=1240)
    public static void blockedCapacityAndSaveLoad(GameTestHelper helper) {
        KettleBlockEntity kettle=setup(helper);
        kettle.output.fill(new FluidStack(SauceContent.fluid("garlic_sauce"),250),FluidAction.EXECUTE);
        helper.runAtTickTime(600,() -> kettle.load(kettle.saveWithoutMetadata()));
        helper.runAtTickTime(1210,() -> {
            helper.assertTrue(kettle.input.getFluidAmount()==1000 && kettle.ingredients.getStackInSlot(0).getCount()==4,"blocked never consumes");
            helper.assertTrue(kettle.output.getFluidAmount()==250,"mismatched output untouched");
            kettle.output.drain(250,FluidAction.EXECUTE);
        });
        helper.runAtTickTime(1220,() -> {
            helper.assertTrue(kettle.output.getFluidAmount()==1000,"resumes completed batch after persistence and unblocking"); helper.succeed();
        });
    }
    @GameTest(template="empty",timeoutTicks=10)
    public static void sidedPortsAndExactRecovery(GameTestHelper helper) {
        KettleBlockEntity kettle=setup(helper);
        kettle.input.drain(375,FluidAction.EXECUTE);
        kettle.output.fill(new FluidStack(SauceContent.fluid("wasabi_sauce"),150),FluidAction.EXECUTE);
        var below=kettle.getCapability(ForgeCapabilities.FLUID_HANDLER,Direction.DOWN).orElseThrow(IllegalStateException::new);
        var above=kettle.getCapability(ForgeCapabilities.FLUID_HANDLER,Direction.UP).orElseThrow(IllegalStateException::new);
        helper.assertTrue(below.fill(new FluidStack(Fluids.WATER,100),FluidAction.EXECUTE)==0,"output rejects fill");
        helper.assertTrue(above.drain(100,FluidAction.EXECUTE).isEmpty(),"input rejects drain");
        var drops=kettle.salvage();
        int water=0,sauce=0,roots=0;
        for(ItemStack stack:drops) {
            if(stack.is(CultivationContent.item("chilli"))) roots+=stack.getCount();
            var cap=stack.getCapability(ForgeCapabilities.FLUID_HANDLER_ITEM).resolve();
            if(cap.isPresent()) {
                FluidStack fluid=cap.get().getFluidInTank(0);
                if(fluid.getFluid()==Fluids.WATER) water+=fluid.getAmount(); else sauce+=fluid.getAmount();
            }
        }
        helper.assertTrue(water==625 && sauce==150 && roots==4,"all exact salvage volumes");
        helper.assertTrue(kettle.salvage().isEmpty(),"salvage idempotent, no duplication"); helper.succeed();
    }
}
