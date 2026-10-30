package com.bettercontent.betterspicyfarmers.runtime;

import com.bettercontent.betterspicyfarmers.api.SpiceApi;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;

/** Completed servings only. Diet's native consumption adapter is the sole nutrition award owner. */
public final class SpiceRuntime {
    public static final ResourceKey<DamageType> CONSUMPTION = ResourceKey.create(Registries.DAMAGE_TYPE,
            new ResourceLocation("better_spicy_farmers", "spice_consumption"));
    private static boolean registered;
    private static boolean completionOwnersFrozen;
    private static final ThreadLocal<Player> PAYING = new ThreadLocal<>();
    private static final java.util.Map<ResourceLocation, java.util.function.Predicate<ItemStack>> EXTERNAL_COMPLETIONS =
            new java.util.LinkedHashMap<>();
    private SpiceRuntime() {}

    public static synchronized void register(IEventBus bus) {
        if (registered) return;
        registered = true;
        SpiceRuntimeConfig.register();
        SpiceRuntimeSync.register(bus);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, SpiceRuntime::finished);
    }

    public static synchronized void registerExternalCompletionOwner(ResourceLocation owner,
            java.util.function.Predicate<ItemStack> manages) {
        if (completionOwnersFrozen) throw new IllegalStateException("Serving completion registration has closed");
        if (EXTERNAL_COMPLETIONS.putIfAbsent(java.util.Objects.requireNonNull(owner),
                java.util.Objects.requireNonNull(manages)) != null)
            throw new IllegalArgumentException("Duplicate serving completion owner: " + owner);
    }

    private static void finished(LivingEntityUseItemEvent.Finish event) {
        completionOwnersFrozen = true;
        if (event.getEntity() instanceof Player player) {
            // Some native drink items finish their animation but reject payment (e.g. already full).
            // A byte-for-byte unchanged result is not a committed item serving; explicit reusable/placed
            // serving adapters invoke applyCompletedServing only after their own portion transaction.
            if (ItemStack.matches(event.getItem(), event.getResultStack())) return;
            if (EXTERNAL_COMPLETIONS.values().stream().anyMatch(owner -> owner.test(event.getItem()))) return;
            applyCompletedServing(player, event.getItem());
        }
    }

    /** Explicit serving adapters call this once AFTER committing their portion, never on right-click/start. */
    public static void applyCompletedServing(Player player, ItemStack serving) {
        applyCompletedUnits(player, SpiceApi.resolveUnits(player, serving));
    }

    /** For a committed, paid serving whose canonical dose was captured before item payment (e.g. beverages). */
    public static void applyCompletedUnits(Player player, double units) {
        if (!(player instanceof ServerPlayer) || player.isCreative() || player.isSpectator()) return;
        double cost = SpiceRuntimeConfig.hpCost(units);
        if (cost == 0) return;
        // No causing/direct entity: no attacker, lifesteal, retaliation or player-kill attribution.
        // In particular do not mark bypasses_deaths_door, and never write health directly.
        DamageSource source = new DamageSource(player.level().registryAccess()
                .registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(CONSUMPTION));
        Player previous = PAYING.get();
        PAYING.set(player);
        try {
            player.hurt(source, (float) cost);
        } finally {
            if (previous == null) PAYING.remove(); else PAYING.set(previous);
        }
    }

    public static boolean isConsumption(DamageSource source) { return source.is(CONSUMPTION); }
    public static boolean isPaying(net.minecraft.world.entity.LivingEntity entity) { return PAYING.get() == entity; }
}
