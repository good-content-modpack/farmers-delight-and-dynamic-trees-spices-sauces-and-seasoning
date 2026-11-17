package com.bettercontent.betterspicyfarmers.seasoning;

/** Actual native block debit, never an item/tick guess. A native cleanup click at zero
 * remaining portions is not food even when the native use returns SUCCESS. */
public final class NativeBiteTransition {
    private NativeBiteTransition() {}

    public static double fraction(int maximum) {
        if (maximum < 1 || maximum > 64) throw new IllegalArgumentException("Invalid native yield");
        return 1D / maximum;
    }

    public static boolean debited(boolean successful, int maximum, int before, int after, boolean sameBlock) {
        if (maximum < 1 || maximum > 64 || before < 0 || before > maximum || after < 0 || after > maximum)
            throw new IllegalArgumentException("Invalid native bite state");
        if (!successful || before == 0) return false;
        if (!sameBlock || after != before - 1)
            throw new IllegalStateException("Successful native bite did not debit exactly one serving");
        return true;
    }
}
