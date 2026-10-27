package com.bettercontent.betterspicyfarmers.seasoning;

import com.bettercontent.betterspicyfarmers.api.SpiceCatalog;
import com.bettercontent.betterspicyfarmers.sauce.SauceContent;
import com.illusivesoulworks.diet.api.DietApi;
import com.illusivesoulworks.diet.api.DietEvent;
import com.illusivesoulworks.diet.common.capability.PlayerDietTracker;
import com.illusivesoulworks.diet.common.data.group.DietGroups;
import com.simibubi.create.content.fluids.spout.FillingBySpout;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.item.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.gametest.*;
import java.util.*;
import java.util.function.Consumer;

/** These tests require the real pinned optional mods. Never substitute adapter-only tests for these. */
@GameTestHolder("better_spicy_farmers")
@PrefixGameTestTemplate(false)
public final class SeasoningCompatibilityGameTests {
    private static net.minecraftforge.common.util.FakePlayer isolatedPlayer(GameTestHelper h,String label) {
        return net.minecraftforge.common.util.FakePlayerFactory.get(h.getLevel(),new com.mojang.authlib.GameProfile(UUID.randomUUID(),label));
    }
    @GameTest(template="empty",timeoutTicks=10)
    public static void actualDietNoPaymentFinish(GameTestHelper h) {
        var player=isolatedPlayer(h,"SpiceDietNoPay"); player.getFoodData().setFoodLevel(20);
        var tracker=com.illusivesoulworks.diet.common.capability.DietCapability.get(player).orElseThrow(() -> new AssertionError("Diet capability unavailable"));
        tracker.initSuite(); tracker.setValue("spice",0); tracker.tick();
        ItemStack food=new ItemStack(Items.BREAD); SeasoningNbt.write(food,new SeasoningDose(Map.of("hot_chilli_sauce",50)));
        com.illusivesoulworks.diet.common.capability.DietCapabilityEventsListener.finishItemUse(
                new net.minecraftforge.event.entity.living.LivingEntityUseItemEvent.Finish(player,food,0,food.copy()));
        h.assertTrue(tracker.getValue("spice")==0,"unchanged no-payment Finish never awards Spice");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=10)
    public static void actualCreateSpoutEntryPoints(GameTestHelper h) {
        ItemStack input=new ItemStack(Items.BREAD,3); FluidStack fluid=new FluidStack(SauceContent.fluid("mustard_sauce"),101);
        h.assertTrue(FillingBySpout.canItemBeFilled(h.getLevel(),input),"actual Create admission");
        int amount=FillingBySpout.getRequiredAmountForItem(h.getLevel(),input,fluid);
        h.assertTrue(amount==50,"actual Create50mB request");
        ItemStack output=FillingBySpout.fillItem(h.getLevel(),amount,input,fluid);
        h.assertTrue(output.getCount()==1 && input.getCount()==2 && fluid.getAmount()==51,"actual Create stack+fluid conservation");
        h.assertTrue(SeasoningNbt.read(output).orElseThrow().totalMb()==50,"actual Create output metadata");
        SeasoningNbt.write(output,new SeasoningDose(Map.of("mustard_sauce",250)));
        h.assertTrue(FillingBySpout.getRequiredAmountForItem(h.getLevel(),output,fluid)<0,"actual Create per-unit cap"); h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=10)
    public static void actualDietGroupedFoodFullHungerAndCancellation(GameTestHelper h) {
        var player=isolatedPlayer(h,"SpiceDietFull"); player.getFoodData().setFoodLevel(20); player.getFoodData().setSaturation(20);
        var group=DietGroups.getGroup(h.getLevel(),"spice").orElseThrow(() -> new AssertionError("Spice group not installed"));
        ItemStack bread=new ItemStack(Items.BREAD); var base=DietApi.getInstance().get(player,bread).get();
        ItemStack seasoned=bread.copy(); SeasoningNbt.write(seasoned,new SeasoningDose(Map.of("hot_chilli_sauce",50)));
        var result=DietApi.getInstance().get(player,seasoned).get();
        for(var entry:base.entrySet()) if(!entry.getKey().getName().equals("spice"))
            h.assertTrue(Objects.equals(entry.getValue(),result.get(entry.getKey())),"already-grouped nonSpice gain preserved");
        float expected=(float)(.2*50*SpiceCatalog.sauce("hot_chilli_sauce").unitsPerMb());
        h.assertTrue(Math.abs(result.getOrDefault(group,0F)-expected)<1e-7,"actual Diet serving result exact");
        PlayerDietTracker tracker=new PlayerDietTracker(player); tracker.initSuite(); tracker.setValue("spice",0); tracker.tick();
        tracker.consume(seasoned); h.assertTrue(Math.abs(tracker.getValue("spice")-expected)<1e-7,"actual full-hunger consume awards once");
        tracker.setValue("spice",0);
        ServingContext.run(seasoned,1,() -> { tracker.consume(seasoned,2,.3F); tracker.consume(seasoned); });
        h.assertTrue(Math.abs(tracker.getValue("spice")-expected)<1e-7,"one placed serving across FoodData+Finish applies Spice once");
        tracker.setValue("spice",0);
        tracker.consume(seasoned); tracker.consume(seasoned);
        h.assertTrue(Math.abs(tracker.getValue("spice")-2*expected)<1e-7,"two distinct paid servings same tick are not suppressed");
        tracker.setValue("spice",0);
        Consumer<DietEvent.ConsumeItemStack> cancel=event -> { if(event.getEntity()==player) event.setCanceled(true); };
        MinecraftForge.EVENT_BUS.addListener(cancel);
        try { tracker.consume(seasoned); h.assertTrue(tracker.getValue("spice")==0,"cancelled native Diet intake awards nothing"); }
        finally { MinecraftForge.EVENT_BUS.unregister(cancel); }
        h.succeed();
    }
}
