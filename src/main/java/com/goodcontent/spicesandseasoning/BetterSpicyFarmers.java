package com.goodcontent.spicesandseasoning;

import com.goodcontent.spicesandseasoning.cultivation.CultivationContent;
import com.goodcontent.spicesandseasoning.data.SpiceData;
import com.goodcontent.spicesandseasoning.kettle.KettleContent;
import com.goodcontent.spicesandseasoning.runtime.SpiceRuntime;
import com.goodcontent.spicesandseasoning.sauce.SauceContent;
import com.goodcontent.spicesandseasoning.seasoning.SeasoningContent;
import com.goodcontent.spicesandseasoning.seasoning.ServingOwnership;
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
        if (ModList.get().isLoaded(ServingOwnership.KC) && ModList.get().isLoaded(ServingOwnership.LEGACY))
            throw new IllegalStateException("Remove legacy Better Cooking before enabling Spices with Kaleidoscope Cookery: both own placed servings");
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
        if (ServingOwnership.allowsKaleidoscope(ModList.get().isLoaded(ServingOwnership.KC),
                ModList.get().isLoaded(ServingOwnership.LEGACY)))
            event.enqueueWork(com.goodcontent.spicesandseasoning.seasoning.KaleidoscopePlacedFood::register);
    }
}
