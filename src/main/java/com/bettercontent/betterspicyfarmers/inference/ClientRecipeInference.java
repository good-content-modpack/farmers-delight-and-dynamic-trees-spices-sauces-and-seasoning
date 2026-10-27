package com.bettercontent.betterspicyfarmers.inference;

import com.bettercontent.betterspicyfarmers.api.SpiceProfilesReloadedEvent;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RecipesUpdatedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid="better_spicy_farmers",value=Dist.CLIENT)
public final class ClientRecipeInference {
    private ClientRecipeInference() {}
    @SubscribeEvent public static void recipes(RecipesUpdatedEvent event) { rebuild(); }
    @SubscribeEvent public static void profiles(SpiceProfilesReloadedEvent event) { rebuild(); }
    private static void rebuild() {
        var level=Minecraft.getInstance().level;
        if(level!=null) RecipeInference.rebuildClient(level.getRecipeManager(),level.registryAccess());
    }
}
