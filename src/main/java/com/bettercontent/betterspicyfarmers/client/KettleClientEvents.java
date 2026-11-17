package com.bettercontent.betterspicyfarmers.client;

import com.bettercontent.betterspicyfarmers.api.SpiceCatalog;
import com.bettercontent.betterspicyfarmers.kettle.KettleContent;
import com.bettercontent.betterspicyfarmers.sauce.SauceContent;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.*;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid=SauceContent.MOD,bus=Mod.EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class KettleClientEvents {
    @SubscribeEvent public static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            MenuScreens.register(KettleContent.MENU.get(),KettleScreen::new);
            for(String id:SpiceCatalog.sauces().keySet()) {
                ItemBlockRenderTypes.setRenderLayer(SauceContent.fluid(id),RenderType.translucent());
                ItemBlockRenderTypes.setRenderLayer(SauceContent.flowing(id),RenderType.translucent());
            }
            // The tagged carrier is not a named SpiceCatalog sauce, but it uses
            // the same translucent sauce texture in tanks and fluid renderers.
            ItemBlockRenderTypes.setRenderLayer(SauceContent.fluid(SauceContent.MIXED),RenderType.translucent());
            ItemBlockRenderTypes.setRenderLayer(SauceContent.flowing(SauceContent.MIXED),RenderType.translucent());
        });
    }
}
