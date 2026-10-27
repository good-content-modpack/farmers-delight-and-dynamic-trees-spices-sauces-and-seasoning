package com.bettercontent.betterspicyfarmers.integration.diet;

import java.util.*;
import java.util.function.Predicate;

/** Idempotent result decoration; never calls a nutrition API or mutates caller maps. */
public final class SpiceResult {
    private SpiceResult() {}
    public static <G> Map<G,Float> decorate(Map<G,Float> original, Predicate<G> isSpice, G spice, double units, boolean eligible) {
        Map<G,Float> result=new LinkedHashMap<>(original);
        result.keySet().removeIf(isSpice);
        if (!Double.isFinite(units) || units<0) throw new IllegalArgumentException("Invalid Spice units");
        if (eligible && spice!=null && units>0) result.put(spice,(float)Math.min(Float.MAX_VALUE,units*.20));
        return Collections.unmodifiableMap(result);
    }
}
