package com.bettercontent.betterspicyfarmers.seasoning;

import com.bettercontent.betterspicyfarmers.sauce.SauceComposition;
import java.util.*;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;

/** Per-food-unit mB and immutable concentration; stack count never multiplies a stored total. */
public record SeasoningDose(Map<String, Integer> millibuckets, Map<String, SauceComposition> compositions) {
    public static final int VERSION = 2, DOSE_MB = 50, MAX_MB = 250;
    public static final SeasoningDose EMPTY = new SeasoningDose(Map.of());
    public SeasoningDose(Map<String, Integer> millibuckets) { this(millibuckets, Map.of()); }
    public SeasoningDose {
        Objects.requireNonNull(millibuckets); Objects.requireNonNull(compositions);
        TreeMap<String,Integer> amounts = new TreeMap<>();
        int total = 0;
        for (var e : millibuckets.entrySet()) {
            if (e.getKey() == null || e.getKey().length() > 80 || !e.getKey().matches("[a-z0-9_]+")
                    || e.getValue() == null || e.getValue() <= 0) throw new IllegalArgumentException("Invalid seasoning entry");
            total = Math.addExact(total, e.getValue());
            amounts.put(e.getKey(), e.getValue());
        }
        if (total > MAX_MB || amounts.size() > 5 || !amounts.keySet().containsAll(compositions.keySet()))
            throw new IllegalArgumentException("Seasoning exceeds bounded per-unit capacity");
        TreeMap<String,SauceComposition> captures = new TreeMap<>();
        compositions.forEach((id, composition) -> {
            if (composition == null || !id.equals(composition.identity())
                    || captures.putIfAbsent(id, composition) != null)
                throw new IllegalArgumentException("Invalid mixture identity");
        });
        millibuckets = Collections.unmodifiableMap(amounts);
        compositions = Collections.unmodifiableMap(captures);
    }
    public int totalMb() { return millibuckets.values().stream().mapToInt(Integer::intValue).sum(); }
    public boolean known(Predicate<String> known) {
        return millibuckets.keySet().stream().allMatch(id -> compositions.containsKey(id) || known.test(id));
    }
    public SeasoningDose add(String sauce, int mb, Predicate<String> known) {
        if (mb != DOSE_MB || !known.test(sauce)) throw new IllegalArgumentException("Not a named 50mB dose");
        Map<String,Integer> result = new TreeMap<>(millibuckets);
        result.merge(sauce, mb, Math::addExact);
        return new SeasoningDose(result, compositions);
    }
    public SeasoningDose add(SauceComposition composition, int mb) {
        return add(composition.identity(), composition, mb);
    }
    public SeasoningDose add(String id, SauceComposition composition, int mb) {
        if (mb != DOSE_MB || !id.equals(composition.identity())) throw new IllegalArgumentException("Not a canonical 50mB dose");
        Map<String,Integer> quantities = new TreeMap<>(millibuckets);
        quantities.merge(id, mb, Math::addExact);
        Map<String,SauceComposition> captures = new TreeMap<>(compositions);
        captures.put(id, composition);
        return new SeasoningDose(quantities, captures);
    }
    public double units(ToDoubleFunction<String> unitsPerMb) {
        double sum = 0;
        for (var e : millibuckets.entrySet()) {
            SauceComposition captured = compositions.get(e.getKey());
            double potency = captured != null ? captured.unitsPerMb() : unitsPerMb.applyAsDouble(e.getKey());
            if (!Double.isFinite(potency) || potency < 0) throw new IllegalArgumentException("Invalid potency");
            sum += potency * e.getValue();
        }
        if (!Double.isFinite(sum)) throw new IllegalArgumentException("Invalid aggregate potency");
        return sum;
    }
}
