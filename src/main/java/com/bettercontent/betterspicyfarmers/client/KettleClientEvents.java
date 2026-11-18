package com.bettercontent.betterspicyfarmers.client;

import com.bettercontent.betterspicyfarmers.kettle.KettleContent;
import com.bettercontent.betterspicyfarmers.sauce.SauceContent;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid = SauceContent.MOD, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class KettleClientEvents {
    @SubscribeEvent public static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            MenuScreens.register(KettleContent.MENU.get(), KettleScreen::new);
            net.minecraft.client.renderer.item.ItemProperties.register(
                    SauceContent.BOTTLE.get(), new net.minecraft.resources.ResourceLocation(SauceContent.MOD, "bottle_state"),
                    (stack, world, living, seed) -> com.bettercontent.betterspicyfarmers.sauce.SauceBottleItem.read(stack)
                            .map(contents -> contents.remainingDoses() == 5 ? 0f : 1f).orElse(2f));
            if (net.minecraftforge.fml.ModList.get().isLoaded("create")) {
                MenuScreens.register(com.bettercontent.betterspicyfarmers.sauce.create.SauceMachineContent.MAKER_MENU.get(), SauceMachineScreen::new);
                MenuScreens.register(com.bettercontent.betterspicyfarmers.sauce.create.SauceMachineContent.SAUCER_MENU.get(), SauceMachineScreen::new);
            }
        });
    }
}
