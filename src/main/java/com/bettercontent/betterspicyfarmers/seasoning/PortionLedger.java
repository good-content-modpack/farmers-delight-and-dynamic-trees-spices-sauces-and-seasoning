package com.bettercontent.betterspicyfarmers.seasoning;

import java.util.*;

/** Conserves integer mB over arbitrary partial serving sequences. */
public record PortionLedger(int remaining, SeasoningDose dose) {
    public PortionLedger { if (remaining < 1 || remaining > 64) throw new IllegalArgumentException("Portions"); Objects.requireNonNull(dose); }
    public SeasoningDose next() {
        Map<String,Integer> share = new TreeMap<>();
        dose.millibuckets().forEach((id,mb) -> { int n=mb/remaining; if(n>0) share.put(id,n); });
        return new SeasoningDose(share);
    }
    public Optional<PortionLedger> consume() {
        if (remaining == 1) return Optional.empty();
        Map<String,Integer> rest = new TreeMap<>(dose.millibuckets());
        next().millibuckets().forEach((id,mb) -> { int n=rest.get(id)-mb; if(n==0) rest.remove(id); else rest.put(id,n); });
        return Optional.of(new PortionLedger(remaining-1,new SeasoningDose(rest)));
    }
}
