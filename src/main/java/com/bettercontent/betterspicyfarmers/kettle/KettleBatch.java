package com.bettercontent.betterspicyfarmers.kettle;

import java.math.BigDecimal;
import java.util.*;

/** Pure deterministic batch accounting, also used by the native block entity. */
public final class KettleBatch {
    public static final int VOLUME = 1000, DURATION = 1200;
    private static final int MAX_SEARCH_STATES = 4096;
    private KettleBatch() {}

    /** Equivalents are recipe quantities, NEVER potency (which can reload independently). */
    public record SlotInput(String root, double rootEquivalents, int count) {
        public SlotInput {
            if (root == null || root.isBlank() || !Double.isFinite(rootEquivalents) || rootEquivalents <= 0 || count < 0 || count > 64)
                throw new IllegalArgumentException("Invalid kettle ingredient");
        }
    }
    public record Consumption(List<Integer> counts) {
        public Consumption { counts = List.copyOf(counts); }
    }
    public static final class PlanningLimitException extends RuntimeException {
        private PlanningLimitException() { super("Exact kettle ingredient search exceeded " + MAX_SEARCH_STATES + " states"); }
    }

    /** Find exact whole-item removals in stable slot order, without rounding fractions.
     * Unrelated roots are rejected; surplus items of a required root stay in their slots.
     * Six slots and a bounded failed-state cache prevent arbitrary profile values from
     * causing an unbounded server-tick search. An excessive search fails closed.
     */
    public static Consumption plan(List<SlotInput> slots, Map<String,Double> recipe) {
        if (slots.size() > 6 || recipe.isEmpty()) return null;
        Set<String> roots = new TreeSet<>();
        for (SlotInput slot : slots) if (slot.count() > 0) roots.add(slot.root());
        if (!roots.equals(recipe.keySet())) return null;
        int[] consumed = new int[slots.size()];
        for (String root : roots) {
            Double target = recipe.get(root);
            if (target == null || !Double.isFinite(target) || target <= 0) return null;
            List<Integer> indices = new ArrayList<>();
            for (int i=0; i<slots.size(); i++) if (slots.get(i).count() > 0 && slots.get(i).root().equals(root)) indices.add(i);
            BigDecimal[] suffix = new BigDecimal[indices.size()+1];
            suffix[indices.size()] = BigDecimal.ZERO;
            for (int i=indices.size()-1; i>=0; i--) {
                SlotInput slot=slots.get(indices.get(i));
                suffix[i]=suffix[i+1].add(BigDecimal.valueOf(slot.rootEquivalents()).multiply(BigDecimal.valueOf(slot.count())));
            }
            if (!solve(slots,indices,suffix,0,BigDecimal.valueOf(target),consumed,new HashSet<>())) return null;
        }
        List<Integer> result = new ArrayList<>();
        for (int count : consumed) result.add(count);
        return new Consumption(result);
    }
    private record State(int index, BigDecimal remaining) {}
    private static boolean solve(List<SlotInput> slots,List<Integer> indices,BigDecimal[] suffix,int index,BigDecimal remaining,int[] consumed,Set<State> failed) {
        if (remaining.signum()==0) return true;
        if (index==indices.size() || remaining.compareTo(suffix[index])>0) return false;
        if (failed.size()>=MAX_SEARCH_STATES) throw new PlanningLimitException();
        State state=new State(index,remaining.stripTrailingZeros());
        if (failed.contains(state)) return false;
        int slotIndex=indices.get(index);
        SlotInput slot=slots.get(slotIndex);
        BigDecimal equivalent=BigDecimal.valueOf(slot.rootEquivalents());
        int max=remaining.divideToIntegralValue(equivalent).min(BigDecimal.valueOf(slot.count())).intValueExact();
        for (int count=max; count>=0; count--) {
            consumed[slotIndex]=count;
            if (solve(slots,indices,suffix,index+1,remaining.subtract(equivalent.multiply(BigDecimal.valueOf(count))),consumed,failed)) return true;
        }
        consumed[slotIndex]=0;
        failed.add(state);
        return false;
    }
    public static boolean matches(Map<String,Integer> inventory, Map<String,Double> recipe) {
        List<SlotInput> slots=new ArrayList<>();
        try {
            for (var item : new TreeMap<>(inventory).entrySet()) slots.add(new SlotInput(item.getKey(),1,item.getValue()));
            return plan(slots,recipe)!=null;
        } catch (IllegalArgumentException invalid) { return false; }
    }
    public static boolean canCommit(int water, String existingSauce, int output, String sauce) {
        return water >= VOLUME && output >= 0 && output <= VOLUME - VOLUME && (output == 0 || Objects.equals(existingSauce,sauce));
    }
    public static int advance(int progress, boolean heated, boolean valid) {
        if (!valid) return 0;
        return heated ? Math.min(DURATION, progress + 1) : progress;
    }
}
