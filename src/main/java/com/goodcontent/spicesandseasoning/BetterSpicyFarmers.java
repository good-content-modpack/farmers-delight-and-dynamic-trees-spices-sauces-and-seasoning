package com.goodcontent.spicesandseasoning;

import com.goodcontent.spicesandseasoning.cultivation.CultivationContent;
import com.goodcontent.spicesandseasoning.data.SpiceData;
import com.goodcontent.spicesandseasoning.kettle.KettleContent;
import com.goodcontent.spicesandseasoning.runtime.SpiceRuntime;
import com.goodcontent.spicesandseasoning.sauce.SauceContent;
import com.goodcontent.spicesandseasoning.seasoning.SeasoningContent;
import com.goodcontent.spicesandseasoning.tree.TreeContent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(BetterSpicyFarmers.MOD_ID)
public final class BetterSpicyFarmers {
    public static final String MOD_ID = "spices_and_seasoning";

    public BetterSpicyFarmers() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        CultivationContent.register(bus);
        TreeContent.register(bus);
        SauceContent.register(bus);
        KettleContent.register(bus);
        if (ModList.get().isLoaded("create"))
            com.goodcontent.spicesandseasoning.sauce.create.SauceMachineContent.register(bus);
        SeasoningContent.register(bus);
        SpiceRuntime.register(bus);
        // Optional cross-mod SPI is installed during construction, before queued
        // common-setup work and gameplay can resolve or commit any serving.
        if (ModList.get().isLoaded("nutrition_and_metabolism"))
            com.goodcontent.spicesandseasoning.api.SpiceContributions.installPhysiology();
        SpiceData.register();
        bus.addListener(this::commonSetup);
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        // Temporary source-cutover guard: the existing Cooking JAR owns these same KC hooks.
        // Retirement removes Cooking atomically; this guard is removed or replaced by a
        // visible incompatibility error at the final active-mod gate.
        if (ModList.get().isLoaded("kaleidoscope_cookery"))
            event.enqueueWork(com.goodcontent.spicesandseasoning.seasoning.KaleidoscopePlacedFood::register);
    }
}
