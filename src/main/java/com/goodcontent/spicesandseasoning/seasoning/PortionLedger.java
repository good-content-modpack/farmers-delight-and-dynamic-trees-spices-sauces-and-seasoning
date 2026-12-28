package com.goodcontent.spicesandseasoning.seasoning;

import java.util.*;

/** Conserves integer mB over arbitrary partial serving sequences. */
public record PortionLedger(int remaining, SeasoningDose dose) {
    public static boolean supportsCount(int count) { return count >= 1 && count <= 64; }
    public PortionLedger { if (!supportsCount(remaining)) throw new IllegalArgumentException("Portions"); Objects.requireNonNull(dose); }
    public SeasoningDose next() {
        Map<String,Integer> share = new TreeMap<>();
        dose.millibuckets().forEach((id,mb) -> { int n=mb/remaining; if(n>0) share.put(id,n); });
        Map<String,com.goodcontent.spicesandseasoning.sauce.SauceComposition> captures = new TreeMap<>();
        share.keySet().forEach(id -> { var composition = dose.compositions().get(id); if (composition != null) captures.put(id, composition); });
        return new SeasoningDose(share, captures);
    }
    public Optional<PortionLedger> consume() {
        if (remaining == 1) return Optional.empty();
        Map<String,Integer> rest = new TreeMap<>(dose.millibuckets());
        next().millibuckets().forEach((id,mb) -> { int n=rest.get(id)-mb; if(n==0) rest.remove(id); else rest.put(id,n); });
        Map<String,com.goodcontent.spicesandseasoning.sauce.SauceComposition> captures = new TreeMap<>();
        rest.keySet().forEach(id -> { var composition = dose.compositions().get(id); if (composition != null) captures.put(id, composition); });
        return Optional.of(new PortionLedger(remaining-1,new SeasoningDose(rest, captures)));
    }
}
