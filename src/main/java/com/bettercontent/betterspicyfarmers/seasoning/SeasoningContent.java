package com.bettercontent.betterspicyfarmers.seasoning;

import com.bettercontent.betterspicyfarmers.api.SpiceProfilesReloadedEvent;
import com.bettercontent.betterspicyfarmers.inference.RecipeInference;
import net.minecraft.world.item.crafting.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.OnDatapackSyncEvent;
import net.minecraftforge.event.server.*;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.*;

public final class SeasoningContent {
    private static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS=DeferredRegister.create(ForgeRegistries.RECIPE_SERIALIZERS,"better_spicy_farmers");
    public static final RegistryObject<RecipeSerializer<SeasoningRecipe>> SERIALIZER=SERIALIZERS.register("seasoning",() -> new SimpleCraftingRecipeSerializer<>(SeasoningRecipe::new));
    private SeasoningContent() {}
    public static void register(IEventBus bus) {
        SERIALIZERS.register(bus);
        MinecraftForge.EVENT_BUS.addListener(SeasoningContent::tooltip);
        MinecraftForge.EVENT_BUS.addListener(SeasoningContent::started);
        MinecraftForge.EVENT_BUS.addListener(SeasoningContent::synced);
        MinecraftForge.EVENT_BUS.addListener(SeasoningContent::stopped);
        MinecraftForge.EVENT_BUS.addListener(net.minecraftforge.eventbus.api.EventPriority.HIGH,SeasoningContent::profiles);
    }
    private static void tooltip(net.minecraftforge.event.entity.player.ItemTooltipEvent event) {
        double units=com.bettercontent.betterspicyfarmers.api.SpiceApi.resolveUnits(event.getEntity(),event.getItemStack());
        if(units>0) event.getToolTip().add(net.minecraft.network.chat.Component.translatable("tooltip.better_spicy_farmers.spice_units",String.format(java.util.Locale.ROOT,"%.4g",units)));
        SeasoningNbt.read(event.getItemStack()).filter(d -> d.totalMb()>0).ifPresent(d -> event.getToolTip().add(net.minecraft.network.chat.Component.translatable("tooltip.better_spicy_farmers.sauce_volume",d.totalMb())));
    }
    private static void started(ServerStartedEvent event) { RecipeInference.rebuild(event.getServer()); }
    private static void synced(OnDatapackSyncEvent event) {
        if(event.getPlayer()==null) RecipeInference.rebuild(event.getPlayerList().getServer());
    }
    private static void stopped(ServerStoppedEvent event) { RecipeInference.clear(); }
    private static void profiles(SpiceProfilesReloadedEvent event) {
        var server=net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer();
        if(server!=null && server.isSameThread()) RecipeInference.rebuild(server);
    }
}
