package com.bettercontent.betterspicyfarmers.seasoning;

import com.bettercontent.betterspicyfarmers.api.SpiceApi;
import com.bettercontent.betterspicyfarmers.api.SpiceCatalog;
import com.bettercontent.betterspicyfarmers.sauce.NativeSauces;
import com.illusivesoulworks.diet.api.DietApi;
import com.illusivesoulworks.diet.api.DietEvent;
import com.illusivesoulworks.diet.common.capability.PlayerDietTracker;
import com.illusivesoulworks.diet.common.data.group.DietGroups;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.item.*;
import net.minecraftforge.common.MinecraftForge;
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
        ItemStack food=new ItemStack(Items.BREAD); SeasoningNbt.write(food,NativeSauces.dose("hot_chilli_sauce",50));
        com.illusivesoulworks.diet.common.capability.DietCapabilityEventsListener.finishItemUse(
                new net.minecraftforge.event.entity.living.LivingEntityUseItemEvent.Finish(player,food,0,food.copy()));
        h.assertTrue(tracker.getValue("spice")==0,"unchanged no-payment Finish never awards Spice");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=10)
    public static void actualDietGroupedFoodFullHungerAndCancellation(GameTestHelper h) {
        var player=isolatedPlayer(h,"SpiceDietFull"); player.getFoodData().setFoodLevel(20); player.getFoodData().setSaturation(20);
        // This standalone SDK loads stock Diet. Physiology's separate integration
        // suite checks the pack's dairy-for-sugars substitution.
        var groups=DietGroups.getGroups(h.getLevel()).stream().map(g -> g.getName()).collect(java.util.stream.Collectors.toSet());
        h.assertTrue(groups.equals(Set.of("fruits","grains","vegetables","proteins","sugars")),"stock five-group Diet registry: "+groups);
        ItemStack bread=new ItemStack(Items.BREAD); var base=DietApi.getInstance().get(player,bread).get();
        ItemStack seasoned=bread.copy(); SeasoningNbt.write(seasoned,NativeSauces.dose("hot_chilli_sauce",50));
        var result=DietApi.getInstance().get(player,seasoned).get();
        float grain=base.getOrDefault(DietGroups.getGroup(h.getLevel(),"grains").orElseThrow(),0F);
        h.assertTrue(grain>0 && base.equals(result),"seasoning preserves the full native bread nutrition result");
        double added=SpiceApi.resolveUnits(player,seasoned)-SpiceApi.resolveUnits(player,bread);
        h.assertTrue(Math.abs(added-50*SpiceCatalog.sauce("hot_chilli_sauce").unitsPerMb())<1e-7,"sauce adds a separate serving dose");
        PlayerDietTracker tracker=new PlayerDietTracker(player); tracker.initSuite(); tracker.tick();
        h.assertTrue(tracker.getValues().keySet().equals(groups),"tracker matches five-group registry");
        var full=Map.copyOf(tracker.getValues());
        ServingContext.run(seasoned,1,() -> { tracker.consume(seasoned,2,.3F); tracker.consume(seasoned); });
        h.assertTrue(full.equals(tracker.getValues()),"unchanged full hunger cannot mint nutrition via FoodData or Finish");

        // Diet only posts ConsumeItemStack when hunger differs from its last tick.
        // Exercise the event, not a no-op at the food cap, for the cancellation proof.
        player.getFoodData().setFoodLevel(10); tracker.tick();
        player.getFoodData().setFoodLevel(15); tracker.setValue("grains",0);
        var before=Map.copyOf(tracker.getValues());
        int[] cancellations={0};
        Consumer<DietEvent.ConsumeItemStack> cancel=event -> {
            if(event.getEntity()==player) { cancellations[0]++; event.setCanceled(true); }
        };
        MinecraftForge.EVENT_BUS.addListener(cancel);
        try { tracker.consume(seasoned); }
        finally { MinecraftForge.EVENT_BUS.unregister(cancel); }
        h.assertTrue(cancellations[0]==1 && before.equals(tracker.getValues()),"cancelled native intake changes no group");
        tracker.consume(seasoned);
        h.assertTrue(Math.abs(tracker.getValue("grains")-grain)<1e-7,"one intake awards exactly the plain serving's grains");
        tracker.consume(seasoned);
        h.assertTrue(Math.abs(tracker.getValue("grains")-2*grain)<1e-7,"two distinct same-tick intakes award twice");
        h.succeed();
    }
}
