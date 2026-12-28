package com.goodcontent.spicesandseasoning.core;

import java.util.function.DoubleSupplier;

/** Server/client-shared arithmetic; actual authoritative intake and damage use the serving resolver. */
public final class SpiceMath {
    public static final double HP_PER_UNIT = 4;
    public static final double HP_CAP = 8;
    public static final double DIET_PER_UNIT = .20;
    public static final double MINING_CAP = .40;
    public static final double MOVEMENT_CAP = .20;
    private SpiceMath() {}

    public static double nonnegative(double value) {
        if (!Double.isFinite(value) || value < 0) throw new IllegalArgumentException("Expected finite nonnegative quantity: " + value);
        return value;
    }
    public static final double MAX_PAID_UNITS = 10_000;
    public static double boundedPaidUnits(double units) { return Math.min(MAX_PAID_UNITS,nonnegative(units)); }
    public static double clampLevel(double value) { return Math.min(1, nonnegative(value)); }
    public static double hpCost(double units) { return hpCost(units, HP_PER_UNIT, HP_CAP); }
    public static double hpCost(double units, double perUnit, double cap) {
        return Math.min(nonnegative(cap), nonnegative(units) * nonnegative(perUnit));
    }
    public static double dietGain(double units) { return Math.min(1, nonnegative(units) * DIET_PER_UNIT); }
    public static double miningBonus(double level, double amplification) { return miningBonus(level, amplification, MINING_CAP); }
    public static double miningBonus(double level, double amplification, double cap) {
        return nonnegative(cap) * Math.min(1, clampLevel(level) * nonnegative(amplification));
    }
    public static double movementBonus(double level, double amplification) { return movementBonus(level, amplification, MOVEMENT_CAP); }
    public static double movementBonus(double level, double amplification, double cap) {
        return nonnegative(cap) * Math.min(1, clampLevel(level) * nonnegative(amplification));
    }
    /** Item consumption eligibility: vanilla hunger/saturation caps, plus a real positive serving dose. */
    public static boolean canEat(int hunger, float saturation, double spiceUnits) {
        if (!supportsFoodState(hunger, saturation)) throw new IllegalArgumentException("Invalid food state");
        double units = nonnegative(spiceUnits);
        return hunger < 20 || saturationRoom(hunger,saturation) || units > 0;
    }

    /** Called only after vanilla declines: invalid legacy FoodData must not enable another path. */
    public static boolean allowsExtraBite(int hunger, float saturation, DoubleSupplier spiceUnits) {
        return supportsFoodState(hunger, saturation) && canEat(hunger, saturation, spiceUnits.getAsDouble());
    }

    public static boolean saturationRoom(int hunger, float saturation) {
        return supportsFoodState(hunger,saturation) && saturation < hunger;
    }

    private static boolean supportsFoodState(int hunger, float saturation) {
        return hunger >= 0 && hunger <= 20 && Float.isFinite(saturation) && saturation >= 0;
    }
}
