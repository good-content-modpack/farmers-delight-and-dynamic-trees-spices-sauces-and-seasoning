package com.bettercontent.betterspicyfarmers.seasoning;

import com.bettercontent.betterspicyfarmers.api.SpiceApi;
import com.bettercontent.betterspicyfarmers.sauce.NativeSauces;
import com.bettercontent.betterspicyfarmers.sauce.SauceBottleItem;
import com.bettercontent.betterspicyfarmers.sauce.create.SaucePoweredGameTests;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Powered Create saucer preserves unrelated food NBT and refuses a sixth application. */
@GameTestHolder("better_spicy_farmers")
@PrefixGameTestTemplate(false)
public final class SeasoningPoweredGameTests {
    @GameTest(templateNamespace="better_spicy_farmers",template="sauce_machine",timeoutTicks=100)
    public static void actualPoweredFoodDosePreservesOriginalStack(GameTestHelper h) { powered(h,0,50); }
    @GameTest(templateNamespace="better_spicy_farmers",template="sauce_machine",timeoutTicks=100)
    public static void actualPoweredFinalDoseStopsAt250(GameTestHelper h) { powered(h,200,250); }
    private static void powered(GameTestHelper h,int initial,int expected) {
        var saucer=SaucePoweredGameTests.powered(h,true,128);
        ItemStack offered=new ItemStack(Items.BREAD);
        offered.setHoverName(Component.literal("Paid powered seasoning"));
        offered.getOrCreateTag().putString("unrelated_fixture_marker","keep-exactly");
        offered.getOrCreateTag().putInt("unrelated_fixture_number",731);
        if(initial>0) SeasoningNbt.write(offered,NativeSauces.dose("hot_chilli_sauce",initial));
        ItemStack original=offered.copy(); original.removeTagKey(SeasoningNbt.KEY);
        saucer.inventory.setStackInSlot(0,offered);
        saucer.inventory.setStackInSlot(1,SauceBottleItem.full(NativeSauces.named("hot_chilli_sauce"),1));
        h.runAtTickTime(40,() -> {
            h.assertTrue(Math.abs(saucer.getSpeed())>=16 && saucer.hasNetwork(),"actual powered Create network");
            ItemStack result=saucer.inventory.getStackInSlot(3);
            h.assertTrue(result.is(Items.BREAD) && result.getCount()==1,"single paid food output");
            ItemStack unrelated=result.copy(); unrelated.removeTagKey(SeasoningNbt.KEY);
            h.assertTrue(ItemStack.matches(original,unrelated),"all original food NBT/name preserved");
            h.assertTrue(SeasoningNbt.read(result).orElseThrow().totalMb()==expected,"one exact 50mB-equivalent splash");
            h.assertTrue(Math.abs(SpiceApi.resolveUnits(null,result)-SpiceApi.resolveUnits(null,original)
                    - expected*NativeSauces.named("hot_chilli_sauce").unitsPerMb())<.000001,
                    "authoritative captured serving resolver receives new sauce dose");
            h.assertTrue(SauceBottleItem.read(saucer.inventory.getStackInSlot(2)).orElseThrow().remainingDoses()==4,
                    "one physical bottle partial returned; no spout/fluid");
        });
        h.runAtTickTime(70,() -> { h.assertTrue(saucer.inventory.getStackInSlot(3).getCount()==1,"no free repeat"); h.succeed(); });
    }
}
