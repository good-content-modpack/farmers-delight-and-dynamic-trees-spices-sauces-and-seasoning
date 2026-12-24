package com.goodcontent.spicesandseasoning.api;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SpiceContributionsTest {
    @Test void immutableTermsMatchEstablishedSpicePolicies() {
        double spice = .45, amp = 1.4;
        var result = SpiceContributions.forNutrition(spice, amp);
        assertEquals(com.goodcontent.spicesandseasoning.runtime.SpiceRuntimeConfig.miningBonus(spice, amp), result.mining());
        assertEquals(com.goodcontent.spicesandseasoning.runtime.SpiceRuntimeConfig.movementBonus(spice, amp), result.movement());
        assertEquals(result.miningCap(), SpiceContributions.forNutrition(1, 2).mining(), 1e-12);
        assertEquals(result.movementCap(), SpiceContributions.forNutrition(1, 2).movement(), 1e-12);
        assertEquals(com.goodcontent.spicesandseasoning.runtime.SpiceRuntimeConfig.miningCap(), result.miningCap());
        assertEquals(com.goodcontent.spicesandseasoning.runtime.SpiceRuntimeConfig.movementCap(), result.movementCap());
        assertEquals(com.goodcontent.spicesandseasoning.runtime.SpiceRuntimeConfig.hpPerUnit(), result.hpPerUnit());
        assertEquals(com.goodcontent.spicesandseasoning.runtime.SpiceRuntimeConfig.hpCap(), result.hpCap());
        assertEquals(com.goodcontent.spicesandseasoning.core.SpiceMath.dietGain(1), SpiceContributions.dietGain(1));
    }
    @Test void invalidInputDoesNotProduceEffectOrAward() {
        assertThrows(IllegalArgumentException.class, () -> SpiceContributions.forNutrition(Double.NaN, 1));
        assertThrows(IllegalArgumentException.class, () -> SpiceContributions.forNutrition(1.1, 1));
        assertThrows(IllegalArgumentException.class, () -> SpiceContributions.forNutrition(.5, -1));
        assertThrows(IllegalArgumentException.class, () -> SpiceContributions.dietGain(Double.POSITIVE_INFINITY));
        assertThrows(IllegalArgumentException.class, () -> SpiceContributions.dietGain(-1));
        assertThrows(IllegalArgumentException.class, () -> new SpiceContributions.Effects(0, Double.NaN, 0, 0, 0, 0));
    }
}
