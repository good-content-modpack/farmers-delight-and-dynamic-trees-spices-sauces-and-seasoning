package com.goodcontent.spicesandseasoning.runtime;

import com.goodcontent.spicesandseasoning.core.SpiceMath;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;

/** Forge SERVER config is synchronized by Forge before joining the world, including remote UI previews. */
public final class SpiceRuntimeConfig {
    private static final ForgeConfigSpec SPEC;
    private static final ForgeConfigSpec.DoubleValue HP_PER_UNIT, HP_CAP, MINING_CAP, MOVEMENT_CAP;
    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        builder.push("spice");
        HP_PER_UNIT = builder.comment("HP cost per completed Spice unit; independent of current nutrition.")
                .defineInRange("hpPerUnit", 4.0, 0.0, 8.0);
        HP_CAP = builder.comment("Maximum HP cost per serving; hard ceiling 8 HP.")
                .defineInRange("hpCap", 8.0, 0.0, 8.0);
        MINING_CAP = builder.comment("Additional correct-tool mining bonus; Nectar remains inside this cap.")
                .defineInRange("miningCap", .40, 0.0, .40);
        MOVEMENT_CAP = builder.comment("Additional movement/swimming bonus; Nectar remains inside this cap.")
                .defineInRange("movementCap", .20, 0.0, .20);
        builder.pop();
        SPEC = builder.build();
    }
    private record Remote(net.minecraft.network.Connection connection, SpiceRuntimeSync.Settings settings) {}
    private static volatile Remote remote;
    private SpiceRuntimeConfig() {}
    static void register() { ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, SPEC); }
    public static double hpCost(double units) {
        return SpiceMath.hpCost(units, hpPerUnit(), hpCap());
    }
    public static double miningBonus(double level, double amplification) {
        return SpiceMath.miningBonus(level, amplification, miningCap());
    }
    public static double movementBonus(double level, double amplification) {
        return SpiceMath.movementBonus(level, amplification, movementCap());
    }
    static boolean owns(ModConfig config) { return config.getSpec() == SPEC; }
    static void acceptRemote(net.minecraft.network.Connection connection, SpiceRuntimeSync.Settings settings) {
        if (connection.isConnected()) remote = new Remote(connection, settings);
    }
    static void clearRemote() { remote = null; }
    static void clearRemote(net.minecraft.network.Connection connection) {
        var previous = remote;
        if (previous != null && (previous.connection() == connection || !previous.connection().isConnected())) remote = null;
    }
    static SpiceRuntimeSync.Settings localSettings() {
        return new SpiceRuntimeSync.Settings(SPEC.isLoaded() ? HP_PER_UNIT.get() : 4,
                SPEC.isLoaded() ? HP_CAP.get() : 8, SPEC.isLoaded() ? MINING_CAP.get() : .40,
                SPEC.isLoaded() ? MOVEMENT_CAP.get() : .20);
    }
    private static SpiceRuntimeSync.Settings settings() {
        var mirror = remote;
        return net.minecraftforge.fml.util.thread.EffectiveSide.get().isClient() && mirror != null && mirror.connection().isConnected()
                ? mirror.settings() : localSettings();
    }
    public static double hpPerUnit() { return settings().hpPerUnit(); }
    public static double hpCap() { return settings().hpCap(); }
    public static double miningCap() { return settings().miningCap(); }
    public static double movementCap() { return settings().movementCap(); }
}
