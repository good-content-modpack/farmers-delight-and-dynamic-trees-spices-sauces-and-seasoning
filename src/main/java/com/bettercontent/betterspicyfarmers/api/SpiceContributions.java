package com.bettercontent.betterspicyfarmers.api;

import com.bettercontent.betterspicyfarmers.core.SpiceMath;
import com.bettercontent.betterspicyfarmers.runtime.SpiceRuntimeConfig;

/** Spice-owned immutable effect terms. A consumer combines these with the other nutrient
 * terms at its one final attribute/cost boundary; this class never writes attributes or Diet. */
public final class SpiceContributions {
    private SpiceContributions() {}

    public record Effects(double mining, double movement, double resourceSavings,
                          double miningCap, double movementCap, double hpPerUnit, double hpCap) {
        public Effects {
            for (double value : new double[]{mining, movement, resourceSavings,
                    miningCap, movementCap, hpPerUnit, hpCap})
                if (!Double.isFinite(value) || value < 0)
                    throw new IllegalArgumentException("Invalid Spice effect contribution");
        }
    }

    public static Effects forNutrition(double spice, double carbAmplification) {
        if (!Double.isFinite(spice) || spice < 0 || spice > 1
                || !Double.isFinite(carbAmplification) || carbAmplification < 0)
            throw new IllegalArgumentException("Invalid Spice/Carbs levels");
        return new Effects(SpiceRuntimeConfig.miningBonus(spice, carbAmplification),
                SpiceRuntimeConfig.movementBonus(spice, carbAmplification),
                Math.min(.85, .50 * spice * carbAmplification),
                SpiceRuntimeConfig.miningCap(), SpiceRuntimeConfig.movementCap(),
                SpiceRuntimeConfig.hpPerUnit(), SpiceRuntimeConfig.hpCap());
    }

    public static double dietGain(double paidUnits) {
        if (!Double.isFinite(paidUnits) || paidUnits < 0 || paidUnits > 10000)
            throw new IllegalArgumentException("Invalid paid Spice units");
        return SpiceMath.dietGain(paidUnits);
    }

    /** Called by Spice's mod constructor ONLY when Physiology's mod ID is loaded.
     * The nested class is never verified or initialized by standalone Spice. */
    public static void installPhysiology() { PhysiologyPresent.install(); }

    private static final class PhysiologyPresent {
        private static void install() {
            com.bettercontent.bettersurvivalphysiology.api.SpiceEffects.register(
                    new net.minecraft.resources.ResourceLocation("better_spicy_farmers", "physiology"),
                    new Provider());
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(NativePlaced.class);
        }

        private static final class Provider implements com.bettercontent.bettersurvivalphysiology.api.SpiceEffects.Provider {
            @Override public double resolveUnits(net.minecraft.world.entity.player.Player player,
                                                 net.minecraft.world.item.ItemStack stack) {
                return SpiceApi.resolveUnits(player, stack);
            }
            @Override public double dietGain(double paidUnits) { return SpiceContributions.dietGain(paidUnits); }
            @Override public com.bettercontent.bettersurvivalphysiology.api.SpiceEffects.Terms terms(
                    double spiceLevel, double carbAmplification) {
                var terms = forNutrition(spiceLevel, carbAmplification);
                return new com.bettercontent.bettersurvivalphysiology.api.SpiceEffects.Terms(
                        terms.mining(), terms.movement(), terms.resourceSavings(),
                        terms.miningCap(), terms.movementCap(), terms.hpPerUnit(), terms.hpCap());
            }
            @Override public void activateEndurance(net.minecraft.server.level.ServerPlayer player,
                    com.bettercontent.bettersurvivalphysiology.metabolism.MetabolicState state,
                    com.bettercontent.bettersurvivalphysiology.nutrition.NutritionSnapshot nutrition) {
                if (nutrition.spice() < com.bettercontent.bettersurvivalphysiology.config.SalienceConfig.FOURTH
                        || state.enduranceReserveCooldown > 0) return;
                if (player.getFoodData().getFoodLevel() <= 2
                        || com.bettercontent.bettersurvivalphysiology.compat.ThirstCompat.isLow(player)
                        || com.bettercontent.bettersurvivalphysiology.compat.EpicFightCompat.isStaminaBelow(player, .10)) {
                    state.enduranceReserveTicks = (int) (10 * 20 *
                            com.bettercontent.bettersurvivalphysiology.metabolism.MetabolicMath.amplification(nutrition.carbs()));
                    state.enduranceReserveCooldown = 2 * 60 * 20;
                    com.bettercontent.bettersurvivalphysiology.runtime.SalienceEvents.deepReserveActivated(player);
                }
            }
            @Override public boolean isConsumption(net.minecraft.world.damagesource.DamageSource source) {
                return com.bettercontent.betterspicyfarmers.runtime.SpiceRuntime.isConsumption(source);
            }
            @Override public void applyCompletedUnits(net.minecraft.world.entity.player.Player player, double units) {
                com.bettercontent.betterspicyfarmers.runtime.SpiceRuntime.applyCompletedUnits(player, units);
            }
            @Override public void registerExternalCompletionOwner(net.minecraft.resources.ResourceLocation owner,
                    java.util.function.Predicate<net.minecraft.world.item.ItemStack> manages) {
                com.bettercontent.betterspicyfarmers.runtime.SpiceRuntime.registerExternalCompletionOwner(owner, manages);
            }
        }

        /** Native placed-food event is emitted ONLY after a successful paid bite.
         * Preserve the existing callback-identity ledger, logout/server cleanup and
         * FakePlayer guard while transferring its one subscriber from core to Spice. */
        private static final class NativePlaced {
            private static final java.util.Map<java.util.UUID,
                    com.bettercontent.bettersurvivalphysiology.nutrition.CommittedServingTokens> COMMITTED =
                    new java.util.HashMap<>();

            @net.minecraftforge.eventbus.api.SubscribeEvent
            public static void completed(com.bettercontent.betterspicyfarmers.api.event.NativePlacedServingEvent event) {
                net.minecraft.server.level.ServerPlayer player = event.player();
                if (player instanceof net.minecraftforge.common.util.FakePlayer
                        || player.connection == null || player.hasDisconnected()) return;
                if (!COMMITTED.computeIfAbsent(player.getUUID(), ignored ->
                        new com.bettercontent.bettersurvivalphysiology.nutrition.CommittedServingTokens())
                        .claim(event)) return;
                com.bettercontent.bettersurvivalphysiology.api.CulinaryNutritionApi.completeNativePlaced(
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
