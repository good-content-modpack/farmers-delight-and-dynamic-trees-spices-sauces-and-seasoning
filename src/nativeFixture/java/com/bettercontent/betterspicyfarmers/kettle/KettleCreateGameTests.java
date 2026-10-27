package com.bettercontent.betterspicyfarmers.kettle;

import com.bettercontent.betterspicyfarmers.sauce.*;
import com.simibubi.create.content.fluids.spout.FillingBySpout;
import com.simibubi.create.content.fluids.transfer.GenericItemEmptying;
import com.simibubi.create.content.fluids.transfer.GenericItemFilling;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.item.*;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.gametest.*;

/** Exact pinned Create transfer algorithms, not substitute fluid-handler calls.
 * A separate in-world pump/pipe rig is still required for transport qualification. */
@GameTestHolder(SauceContent.MOD)
@PrefixGameTestTemplate(false)
public final class KettleCreateGameTests {
    @GameTest(template="empty",timeoutTicks=20)
    public static void actualCreateBottleTransfer(GameTestHelper helper) {
        for(String id:com.bettercontent.betterspicyfarmers.api.SpiceCatalog.sauces().keySet()) {
            var level=helper.getLevel();
            ItemStack partial=SauceBottleItem.create(id,150);
            helper.assertTrue(GenericItemEmptying.canItemBeEmptied(level,partial),"Create accepts partial bottle");
            var simulated=GenericItemEmptying.emptyItem(level,partial,true);
            helper.assertTrue(simulated.getFirst().getAmount()==150 && partial.getCount()==1,"Create simulation exact and unchanged");
            var emptied=GenericItemEmptying.emptyItem(level,partial,false);
            helper.assertTrue(emptied.getFirst().getAmount()==150 && emptied.getFirst().getFluid()==SauceContent.fluid(id),"Create empties exact named fluid");
            helper.assertTrue(emptied.getSecond().is(Items.GLASS_BOTTLE) && partial.isEmpty(),"Create returns glass once");
            ItemStack bottle=SauceBottleItem.create(id,150);
            FluidStack supply=new FluidStack(SauceContent.fluid(id),100);
            ItemStack full=GenericItemFilling.fillItem(level,100,bottle,supply);
            helper.assertTrue(full.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.FLUID_HANDLER_ITEM).orElseThrow(IllegalStateException::new).getFluidInTank(0).getAmount()==250,"Create fills partial remainder");
            FluidStack spoutTank=new FluidStack(SauceContent.fluid(id),500);
            ItemStack glass=new ItemStack(Items.GLASS_BOTTLE);
            ItemStack spoutResult=FillingBySpout.fillItem(level,250,glass,spoutTank);
            helper.assertTrue(spoutResult.is(SauceContent.bottle(id)),"Create recipe fills named bottle");
            helper.assertTrue(spoutTank.getAmount()==250,"spout debits250 exactly");
        }
        helper.succeed();
    }
}
