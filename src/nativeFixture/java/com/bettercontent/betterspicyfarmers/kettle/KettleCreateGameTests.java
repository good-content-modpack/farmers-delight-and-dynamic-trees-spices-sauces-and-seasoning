package com.bettercontent.betterspicyfarmers.kettle;

import com.bettercontent.betterspicyfarmers.sauce.SauceContent;
import com.bettercontent.betterspicyfarmers.sauce.create.SauceMachineBlock;
import com.bettercontent.betterspicyfarmers.sauce.create.SauceMachineContent;
import com.bettercontent.betterspicyfarmers.sauce.create.SauceMachineEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Real registered Create-facing machine ports; no fluid bottle/spout compatibility. */
@GameTestHolder(SauceContent.MOD)
@PrefixGameTestTemplate(false)
public final class KettleCreateGameTests {
    @GameTest(templateNamespace="better_spicy_farmers",template="sauce_machine",timeoutTicks=20)
    public static void rearShaftAndCapabilityLifecycle(GameTestHelper h) {
        var pos = h.absolutePos(new BlockPos(2,2,2));
        var block=SauceMachineContent.MAKER.get();
        var state=block.defaultBlockState().setValue(SauceMachineBlock.FACING,Direction.EAST);
        h.getLevel().setBlock(pos,state,3);
        var maker=(SauceMachineEntity)h.getLevel().getBlockEntity(pos);
        h.assertTrue(block.hasShaftTowards(h.getLevel(),pos,state,Direction.WEST),"rear shaft west for east-facing machine");
        h.assertTrue(!block.hasShaftTowards(h.getLevel(),pos,state,Direction.EAST),"front never a shaft");
        h.assertTrue(maker.calculateStressApplied()==8,"maker kinetic stress impact 8 SU/RPM");
        var top=maker.getCapability(ForgeCapabilities.ITEM_HANDLER,Direction.UP);
        var bottom=maker.getCapability(ForgeCapabilities.ITEM_HANDLER,Direction.DOWN);
        var side=maker.getCapability(ForgeCapabilities.ITEM_HANDLER,Direction.EAST);
        h.assertTrue(top.isPresent() && bottom.isPresent() && side.isPresent(),"real sided handlers present");
        h.assertTrue(top.orElseThrow(IllegalStateException::new).insertItem(0,new ItemStack(Items.CARROT),true).is(Items.CARROT),
                "non-spice top input rejected");
        h.assertTrue(side.orElseThrow(IllegalStateException::new).insertItem(0,new ItemStack(Items.GLASS_BOTTLE,4),false).isEmpty(),
                "horizontal four glass accepted");
        h.assertTrue(maker.inventory.getStackInSlot(6).getCount()==4,"horizontal handler maps bottle buffer");
        maker.invalidateCaps();
        h.assertTrue(!top.isPresent() && !bottom.isPresent() && !side.isPresent(),"old handler invalid after removal");
        maker.reviveCaps();
        h.assertTrue(maker.getCapability(ForgeCapabilities.ITEM_HANDLER,Direction.UP).isPresent(),"new handler revived");
        h.succeed();
    }
}
