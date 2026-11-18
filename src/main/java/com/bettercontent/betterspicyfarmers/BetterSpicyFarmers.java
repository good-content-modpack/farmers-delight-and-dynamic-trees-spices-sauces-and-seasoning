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
        if (ModList.get().isLoaded("create"))
            com.bettercontent.betterspicyfarmers.sauce.create.SauceMachineContent.register(bus);
        SeasoningContent.register(bus);
        SpiceRuntime.register(bus);
        // Optional cross-mod SPI is installed during construction, before queued
        // common-setup work and gameplay can resolve or commit any serving.
        if (ModList.get().isLoaded("better_survival_physiology"))
            com.bettercontent.betterspicyfarmers.api.SpiceContributions.installPhysiology();
        SpiceData.register();
        bus.addListener(this::commonSetup);
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        if (ModList.get().isLoaded("diet")) event.enqueueWork(DietIntegration::register);
        // Temporary source-cutover guard: the existing Cooking JAR owns these same KC hooks.
        // Retirement removes Cooking atomically; this guard is removed or replaced by a
        // visible incompatibility error at the final active-mod gate.
        if (ModList.get().isLoaded("kaleidoscope_cookery"))
            event.enqueueWork(com.bettercontent.betterspicyfarmers.seasoning.KaleidoscopePlacedFood::register);
    }
}
