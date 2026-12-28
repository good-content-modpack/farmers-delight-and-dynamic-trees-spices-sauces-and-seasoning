package com.goodcontent.spicesandseasoning.seasoning;

/** A legacy and current implementation must never both own a native KC bite. */
public final class ServingOwnership {
    public static final String KC = "kaleidoscope_cookery";
    public static final String LEGACY = "better_cooking";
    private ServingOwnership() {}

    public static boolean allowsKaleidoscope(boolean kaleidoscope, boolean legacy) {
        return kaleidoscope && !legacy;
    }
}
