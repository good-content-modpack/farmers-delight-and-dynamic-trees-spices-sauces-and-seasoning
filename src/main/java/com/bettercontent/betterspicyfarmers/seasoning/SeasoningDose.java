package com.bettercontent.betterspicyfarmers.seasoning;

import java.util.*;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;

/** Immutable, per-food-unit sauce quantities. No original food copies or batch provenance. */
public record SeasoningDose(Map<String, Integer> millibuckets) {
    public static final int VERSION = 1, DOSE_MB = 50, MAX_MB = 250;
    public static final SeasoningDose EMPTY = new SeasoningDose(Map.of());
    public SeasoningDose {
        Objects.requireNonNull(millibuckets);
        TreeMap<String,Integer> copy = new TreeMap<>();
        int total = 0;
        for (var e : millibuckets.entrySet()) {
            if (e.getKey() == null || !e.getKey().matches("[a-z0-9_]+") || e.getValue() == null || e.getValue() <= 0)
                throw new IllegalArgumentException("Invalid seasoning entry");
            total = Math.addExact(total, e.getValue());
            copy.put(e.getKey(), e.getValue());
        }
        if (total > MAX_MB) throw new IllegalArgumentException("Seasoning exceeds per-unit capacity");
        millibuckets = Collections.unmodifiableMap(copy);
    }
    public int totalMb() { return millibuckets.values().stream().mapToInt(Integer::intValue).sum(); }
    public boolean known(Predicate<String> known) { return millibuckets.keySet().stream().allMatch(known); }
    public SeasoningDose add(String sauce, int mb, Predicate<String> known) {
        if (mb != DOSE_MB || !known.test(sauce)) throw new IllegalArgumentException("Not a named 50mB dose");
        Map<String,Integer> result = new TreeMap<>(millibuckets);
        result.merge(sauce, mb, Math::addExact);
        return new SeasoningDose(result);
    }
    public double units(ToDoubleFunction<String> unitsPerMb) {
        double sum = 0;
        for (var e : millibuckets.entrySet()) {
            double potency = unitsPerMb.applyAsDouble(e.getKey());
            if (!Double.isFinite(potency) || potency < 0) throw new IllegalArgumentException("Invalid potency");
            sum += potency * e.getValue();
        }
        if (!Double.isFinite(sum)) throw new IllegalArgumentException("Invalid aggregate potency");
        return sum;
    }
}
