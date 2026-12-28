package com.goodcontent.spicesandseasoning.inference;

import com.goodcontent.spicesandseasoning.api.SpiceProfilesReloadedEvent;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RecipesUpdatedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid="spices_and_seasoning",value=Dist.CLIENT)
public final class ClientRecipeInference {
    private ClientRecipeInference() {}
    @SubscribeEvent public static void recipes(RecipesUpdatedEvent event) { rebuild(); }
    @SubscribeEvent public static void profiles(SpiceProfilesReloadedEvent event) {
        // The profile packet precedes Forge's recipe packet in both login and reload.
        // Invalidate now; RecipesUpdatedEvent rebuilds on the new client recipe manager.
        if (event.source() == SpiceProfilesReloadedEvent.Source.CLIENT_SYNC && Minecraft.getInstance().isSameThread())
            RecipeInference.clearClient();
    }
    @SubscribeEvent public static void logout(net.minecraftforge.client.event.ClientPlayerNetworkEvent.LoggingOut event) {
        RecipeInference.clearClient();
    }
    private static void rebuild() {
        var level=Minecraft.getInstance().level;
        if(level!=null) RecipeInference.rebuildClient(level.getRecipeManager(),level.registryAccess());
    }
}
