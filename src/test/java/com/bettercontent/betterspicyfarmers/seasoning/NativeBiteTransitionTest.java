package com.bettercontent.betterspicyfarmers.seasoning;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class NativeBiteTransitionTest {
    @Test void actualFinalPortionMovesToNativeExhaustedState() {
        assertEquals(.25, NativeBiteTransition.fraction(4));
        assertEquals(1D / 9D, NativeBiteTransition.fraction(9));
        assertThrows(IllegalArgumentException.class, () -> NativeBiteTransition.fraction(0));
        assertTrue(NativeBiteTransition.debited(true, 4, 1, 0, true));
        assertTrue(NativeBiteTransition.debited(true, 4, 4, 3, true));
    }

    @Test void cleanupAndRejectedUsesNeverPay() {
        assertFalse(NativeBiteTransition.debited(true, 4, 0, 0, false));
        assertFalse(NativeBiteTransition.debited(false, 4, 2, 2, true));
    }

    @Test void successfulWrongOrUnpaidTransitionFailsVisibly() {
        assertThrows(IllegalStateException.class, () -> NativeBiteTransition.debited(true, 4, 2, 2, true));
        assertThrows(IllegalStateException.class, () -> NativeBiteTransition.debited(true, 4, 2, 1, false));
        assertThrows(IllegalStateException.class, () -> NativeBiteTransition.debited(true, 4, 2, 0, true));
        assertThrows(IllegalArgumentException.class, () -> NativeBiteTransition.debited(true, 4, 5, 4, true));
    }
}
