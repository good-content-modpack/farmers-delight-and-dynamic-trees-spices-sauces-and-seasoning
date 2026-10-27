package com.bettercontent.betterspicyfarmers;

import com.bettercontent.betterspicyfarmers.cultivation.CultivationContent;
import com.bettercontent.betterspicyfarmers.data.SpiceData;
import com.bettercontent.betterspicyfarmers.integration.diet.DietIntegration;
import com.bettercontent.betterspicyfarmers.kettle.KettleContent;
import com.bettercontent.betterspicyfarmers.runtime.SpiceRuntime;
import com.bettercontent.betterspicyfarmers.sauce.SauceContent;
import com.bettercontent.betterspicyfarmers.seasoning.SeasoningContent;
import com.bettercontent.betterspicyfarmers.tree.TreeContent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(BetterSpicyFarmers.MOD_ID)
public final class BetterSpicyFarmers {
    public static final String MOD_ID = "better_spicy_farmers";

    public BetterSpicyFarmers() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        CultivationContent.register(bus);
        TreeContent.register(bus);
        SauceContent.register(bus);
        KettleContent.register(bus);
        SeasoningContent.register(bus);
        SpiceRuntime.register(bus);
        SpiceData.register();
        bus.addListener(this::commonSetup);
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        if (ModList.get().isLoaded("diet")) event.enqueueWork(DietIntegration::register);
    }
}
