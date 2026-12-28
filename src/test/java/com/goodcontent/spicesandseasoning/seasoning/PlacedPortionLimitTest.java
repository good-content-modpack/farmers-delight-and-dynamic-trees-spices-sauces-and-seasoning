package com.goodcontent.spicesandseasoning.seasoning;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PlacedPortionLimitTest {
    @Test void adapterBoundaryUsesExactlyThePersistableRange() {
        for (int count : new int[] {Integer.MIN_VALUE, -1, 0, 65, Integer.MAX_VALUE}) {
            assertEquals(0, PlacedFoodAdapters.boundedRemaining(count));
            assertFalse(PortionLedger.supportsCount(count));
        }
        for (int count : new int[] {1, 64}) {
            assertEquals(count, PlacedFoodAdapters.boundedRemaining(count));
            assertTrue(PortionLedger.supportsCount(count));
        }
    }
}
