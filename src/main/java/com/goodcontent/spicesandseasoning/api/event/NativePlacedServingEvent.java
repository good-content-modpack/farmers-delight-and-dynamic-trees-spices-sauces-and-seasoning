package com.goodcontent.spicesandseasoning.api.event;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.eventbus.api.Event;

/** One successfully debited native placed bite. The event object itself is its committed-use
 * identity; constructing a preview or extracting a slice must never post it. */
public final class NativePlacedServingEvent extends Event {
    private final ServerPlayer player;
    private final ItemStack serving;
    private final int hunger;
    private final float saturationModifier;
    private final double fraction;
    private final double spiceUnits;

    public NativePlacedServingEvent(ServerPlayer player, ItemStack serving, int hunger,
                                    float saturationModifier, double fraction, double spiceUnits) {
        if (player == null || serving == null || serving.isEmpty() || hunger < 0 || hunger > 64
                || !Float.isFinite(saturationModifier) || saturationModifier < 0 || saturationModifier > 64
                || !Double.isFinite(fraction) || fraction <= 0 || fraction > 1
                || !Double.isFinite(spiceUnits) || spiceUnits < 0 || spiceUnits > com.goodcontent.spicesandseasoning.core.SpiceMath.MAX_PAID_UNITS)
            throw new IllegalArgumentException("Invalid actual placed serving");
        this.player = player;
        this.serving = serving.copyWithCount(1);
        this.hunger = hunger;
        this.saturationModifier = saturationModifier;
        this.fraction = fraction;
        this.spiceUnits = spiceUnits;
    }

    public ServerPlayer player() { return player; }
    public ItemStack serving() { return serving.copy(); }
    public int hunger() { return hunger; }
    public float saturationModifier() { return saturationModifier; }
    /** Native hunger is ALREADY one bite; fraction scales only whole-item potency/mirrors. */
    public double fraction() { return fraction; }
    /** Paid per-bite Spice snapshot, resolved once inside the native serving scope. */
    public double spiceUnits() { return spiceUnits; }
}
