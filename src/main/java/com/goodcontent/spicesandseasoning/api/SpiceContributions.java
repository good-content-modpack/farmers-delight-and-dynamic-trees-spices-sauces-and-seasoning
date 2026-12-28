package com.goodcontent.spicesandseasoning.api;

import com.goodcontent.spicesandseasoning.core.SpiceMath;
import com.goodcontent.spicesandseasoning.runtime.SpiceRuntimeConfig;

/** Spice-owned immutable effect terms. A consumer combines these with the other nutrient
 * terms at its one final attribute/cost boundary; this class never writes attributes or Diet. */
public final class SpiceContributions {
    private SpiceContributions() {}

    public record Effects(double mining, double movement,
                          double miningCap, double movementCap, double hpPerUnit, double hpCap) {
        public Effects {
            for (double value : new double[]{mining, movement,
                    miningCap, movementCap, hpPerUnit, hpCap})
                if (!Double.isFinite(value) || value < 0)
                    throw new IllegalArgumentException("Invalid Spice effect contribution");
        }
    }

    public static Effects forNutrition(double spice, double amplification) {
        if (!Double.isFinite(spice) || spice < 0 || spice > 1
                || !Double.isFinite(amplification) || amplification < 0)
            throw new IllegalArgumentException("Invalid Spice/Sugar levels");
        return new Effects(SpiceRuntimeConfig.miningBonus(spice, amplification),
                SpiceRuntimeConfig.movementBonus(spice, amplification),
                SpiceRuntimeConfig.miningCap(), SpiceRuntimeConfig.movementCap(),
                SpiceRuntimeConfig.hpPerUnit(), SpiceRuntimeConfig.hpCap());
    }

    public static double dietGain(double paidUnits) {
        if (!Double.isFinite(paidUnits) || paidUnits < 0 || paidUnits > SpiceMath.MAX_PAID_UNITS)
            throw new IllegalArgumentException("Invalid paid Spice units");
        return SpiceMath.dietGain(paidUnits);
    }

    /** Called by Spice's mod constructor ONLY when Physiology's mod ID is loaded.
     * The nested class is never verified or initialized by standalone Spice. */
    public static void installPhysiology() { PhysiologyPresent.install(); }

    private static final class PhysiologyPresent {
        private static void install() {
            com.goodcontent.nutritionandmetabolism.api.SpiceEffects.register(
                    new net.minecraft.resources.ResourceLocation("spices_and_seasoning", "physiology"),
                    new Provider());
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(NativePlaced.class);
        }

        private static final class Provider implements com.goodcontent.nutritionandmetabolism.api.SpiceEffects.Provider {
            @Override public double resolveUnits(net.minecraft.world.entity.player.Player player,
                                                 net.minecraft.world.item.ItemStack stack) {
                return SpiceMath.boundedPaidUnits(SpiceApi.resolveUnits(player, stack));
            }
            @Override public double dietGain(double paidUnits) { return SpiceContributions.dietGain(paidUnits); }
            @Override public com.goodcontent.nutritionandmetabolism.api.SpiceEffects.Terms terms(
                    double spiceLevel, double amplification) {
                var terms = forNutrition(spiceLevel, amplification);
                return new com.goodcontent.nutritionandmetabolism.api.SpiceEffects.Terms(
                        terms.mining(), terms.movement(),
                        terms.miningCap(), terms.movementCap(), terms.hpPerUnit(), terms.hpCap());
            }
            @Override public boolean isConsumption(net.minecraft.world.damagesource.DamageSource source) {
                return com.goodcontent.spicesandseasoning.runtime.SpiceRuntime.isConsumption(source);
            }
            @Override public void applyCompletedUnits(net.minecraft.world.entity.player.Player player, double units) {
                com.goodcontent.spicesandseasoning.runtime.SpiceRuntime.applyCompletedUnits(player, units);
            }
            @Override public void registerExternalCompletionOwner(net.minecraft.resources.ResourceLocation owner,
                    java.util.function.Predicate<net.minecraft.world.item.ItemStack> manages) {
                com.goodcontent.spicesandseasoning.runtime.SpiceRuntime.registerExternalCompletionOwner(owner, manages);
            }
        }

        /** Native placed-food event is emitted ONLY after a successful paid bite.
         * Preserve the existing callback-identity ledger, logout/server cleanup and
         * FakePlayer guard while transferring its one subscriber from core to Spice. */
        private static final class NativePlaced {
            private static final java.util.Map<java.util.UUID,
                    com.goodcontent.nutritionandmetabolism.nutrition.CommittedServingTokens> COMMITTED =
                    new java.util.HashMap<>();

            @net.minecraftforge.eventbus.api.SubscribeEvent
            public static void completed(com.goodcontent.spicesandseasoning.api.event.NativePlacedServingEvent event) {
                net.minecraft.server.level.ServerPlayer player = event.player();
                if (player instanceof net.minecraftforge.common.util.FakePlayer
                        || player.connection == null || player.hasDisconnected()) return;
                if (!COMMITTED.computeIfAbsent(player.getUUID(), ignored ->
                        new com.goodcontent.nutritionandmetabolism.nutrition.CommittedServingTokens())
                        .claim(event)) return;
                com.goodcontent.nutritionandmetabolism.api.CulinaryNutritionApi.completeNativePlaced(
                        player, event.serving(), event.hunger(), event.saturationModifier(),
                        event.fraction(), event.spiceUnits());
            }

            @net.minecraftforge.eventbus.api.SubscribeEvent
            public static void loggedOut(net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent event) {
                COMMITTED.remove(event.getEntity().getUUID());
            }
            @net.minecraftforge.eventbus.api.SubscribeEvent
            public static void serverStopped(net.minecraftforge.event.server.ServerStoppedEvent event) {
                COMMITTED.clear();
            }
        }
    }
}
