package com.bettercontent.betterspicyfarmers.seasoning;

import com.bettercontent.betterspicyfarmers.api.SpiceApi;
import com.bettercontent.betterspicyfarmers.sauce.create.SaucePoweredGameTests;
import java.util.Map;
import net.minecraft.gametest.framework.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import net.minecraftforge.gametest.*;

/** Real motor/cog/pump/pipes/spout/depot ticks using the sauce owner's shared rig.
 * No direct FillingBySpout call, fluid transfer loop, callback, downstream speed,
 * or held-item setter. These are authored native gates, not claimed native passes.
 */
@GameTestHolder("better_spicy_farmers")
@PrefixGameTestTemplate(false)
public final class SeasoningPoweredGameTests {
    @GameTest(template="empty",timeoutTicks=1800)
    public static void actualPoweredFoodDose50PreservesOriginalStack(GameTestHelper h) { powered(h,0,50,50); }
    @GameTest(template="empty",timeoutTicks=1800)
    public static void actualPoweredFinalDoseStopsAt250WithFluidRemaining(GameTestHelper h) { powered(h,200,100,250); }
    private static void powered(GameTestHelper h,int initial,int supplied,int expected) {
        h.assertTrue(SeasoningDose.DOSE_MB==50 && SeasoningDose.MAX_MB==250,"shipping50mB dose/250mB item defaults unchanged");
        var rig=SaucePoweredGameTests.spoutRig(h,"hot_chilli_sauce",supplied);
        ItemStack offered=new ItemStack(Items.BREAD); offered.setHoverName(Component.literal("Paid powered seasoning"));
        offered.getOrCreateTag().putString("unrelated_fixture_marker","keep-exactly"); offered.getOrCreateTag().putInt("unrelated_fixture_number",731);
        if(initial>0) SeasoningNbt.write(offered,new SeasoningDose(Map.of("hot_chilli_sauce",initial)));
        ItemStack original=offered.copy(); original.removeTagKey(SeasoningNbt.KEY);
        var player=SaucePoweredGameTests.putOnDepot(h,rig,offered);
        int[] stable={0},previous={initial},applications={0}; boolean[] moving={false};
        h.runAtTickTime(400,() -> h.assertTrue(moving[0],"actual native kinetics reached pump, not a forced processing callback"));
        h.runAtTickTime(1600,() -> {
            ItemStack held=SaucePoweredGameTests.depot(h,rig).getHeldItem();
            h.assertTrue(SeasoningNbt.read(held).orElseThrow().totalMb()==expected && SaucePoweredGameTests.sourceMb(h,rig)==0,
                    "powered food deadline: held="+held+", source="+SaucePoweredGameTests.sourceMb(h,rig)+", spout="+SaucePoweredGameTests.spoutMb(h,rig));
        });
        h.onEachTick(() -> {
            var pump=SaucePoweredGameTests.pump(h,rig); if(pump.getSpeed()!=0 && pump.hasSource()) moving[0]=true;
            ItemStack held=SaucePoweredGameTests.depot(h,rig).getHeldItem(); if(held.isEmpty()) { stable[0]=0; return; }
            h.assertTrue(held.is(Items.BREAD) && held.getCount()==1,"actual depot/spout retains exactly the original single food");
            ItemStack unrelated=held.copy(); unrelated.removeTagKey(SeasoningNbt.KEY);
            h.assertTrue(ItemStack.matches(original,unrelated),"native output preserves food identity, display name and all unrelated NBT");
            int mb=SeasoningNbt.read(held).orElseThrow().totalMb();
            if(mb!=previous[0]) {
                h.assertTrue(mb-previous[0]==50,"each observed actual powered application adds exactly50mB");
                applications[0]++; previous[0]=mb;
            }
            h.assertTrue(mb>=initial && mb<=250,"native machine cannot remove seasoning or exceed item capacity");
            if(mb!=expected || SaucePoweredGameTests.sourceMb(h,rig)!=0) { stable[0]=0; return; }
            h.assertTrue(moving[0] && applications[0]==1,"one actual powered application, no duplicate callback award");
            h.assertTrue(SaucePoweredGameTests.spoutMb(h,rig)==supplied-(expected-initial),"exact50mB paid, no unobserved pipeline loss or free sauce");
            h.assertTrue(SaucePoweredGameTests.sourceMb(h,rig)+SaucePoweredGameTests.spoutMb(h,rig)+mb-initial==supplied,"finite source plus output delta conserved");
            h.assertTrue(SeasoningNbt.read(held).orElseThrow().millibuckets().equals(Map.of("hot_chilli_sauce",expected)),"only supplied named sauce recorded");
            double units=SpiceApi.resolveUnits(player,held),intrinsic=SpiceApi.resolveUnits(player,original);
            h.assertTrue(Math.abs(units-intrinsic-expected*.016)<.000001,"actual powered-food output feeds authoritative per-item resolver");
            if(++stable[0]>=40) h.succeed();
        });
    }
}
