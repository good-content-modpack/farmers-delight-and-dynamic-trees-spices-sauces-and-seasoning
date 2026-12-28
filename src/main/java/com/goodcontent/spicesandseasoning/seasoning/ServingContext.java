package com.goodcontent.spicesandseasoning.seasoning;

import net.minecraft.world.item.ItemStack;

/** Bounded synchronous native serving bridge. No exact-batch provenance is persisted. */
public final class ServingContext {
    private static final class Serving {
        final ItemStack stack; final double intrinsicFraction; final Serving previous; boolean awarded;
        Serving(ItemStack stack,double fraction,Serving previous) { this.stack=stack; intrinsicFraction=fraction; this.previous=previous; }
    }
    private static final ThreadLocal<Serving> CURRENT=new ThreadLocal<>();
    private ServingContext() {}
    public static ItemStack currentOr(ItemStack original) {
        Serving current=CURRENT.get(); return current==null ? original : current.stack;
    }
    public static ItemStack currentOrGet(java.util.function.Supplier<ItemStack> fallback) {
        Serving current = CURRENT.get();
        return current == null ? fallback.get() : current.stack;
    }
    public static double intrinsicFraction(ItemStack stack) {
        Serving current=CURRENT.get();
        return current!=null && ItemStack.isSameItemSameTags(current.stack,stack) ? current.intrinsicFraction : 1;
    }
    /** Called ONLY at native result application, never from previews/recursive API lookups. */
    public static boolean claimSpice() {
        Serving current=CURRENT.get(); if(current==null) return true;
        if(current.awarded) return false; current.awarded=true; return true;
    }
    public static void begin(ItemStack stack,double fraction) {
        if(!Double.isFinite(fraction) || fraction<=0 || fraction>1) throw new IllegalArgumentException("Serving fraction");
        CURRENT.set(new Serving(stack,fraction,CURRENT.get()));
    }
    public static void end() {
        Serving current=CURRENT.get();
        if(current==null || current.previous==null) CURRENT.remove(); else CURRENT.set(current.previous);
    }
    public static <T> T call(ItemStack stack,double fraction,java.util.function.Supplier<T> action) {
        begin(stack,fraction);
        try { return action.get(); } finally { end(); }
    }
    public static void run(ItemStack stack,double fraction,Runnable action) {
        begin(stack,fraction);
        try { action.run(); } finally { end(); }
    }
}
