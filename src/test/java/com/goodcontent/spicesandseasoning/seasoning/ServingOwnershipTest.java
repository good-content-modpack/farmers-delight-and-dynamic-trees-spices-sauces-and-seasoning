package com.goodcontent.spicesandseasoning.seasoning;

import com.goodcontent.spicesandseasoning.core.SpiceMath;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ServingOwnershipTest {
    @Test void onlyKaleidoscopeWithoutTheLegacyOwnerIsEligible() {
        assertTrue(ServingOwnership.allowsKaleidoscope(true,false));
        assertFalse(ServingOwnership.allowsKaleidoscope(true,true));
        assertFalse(ServingOwnership.allowsKaleidoscope(false,true));
        assertFalse(ServingOwnership.allowsKaleidoscope(false,false));
    }

    @Test void paidDoseAndSaturationThresholdsRemainConsistent() {
        assertEquals(10_000,SpiceMath.boundedPaidUnits(10_000));
        assertEquals(10_000,SpiceMath.boundedPaidUnits(10_001));
        assertEquals(SpiceMath.dietGain(10_000),SpiceMath.dietGain(SpiceMath.boundedPaidUnits(10_001)));
        assertThrows(IllegalArgumentException.class, () -> SpiceMath.boundedPaidUnits(Double.NaN));
        assertFalse(SpiceMath.saturationRoom(20,20));
        assertTrue(SpiceMath.saturationRoom(20,19));
        assertTrue(SpiceMath.allowsExtraBite(20,19,() -> 0));
        assertFalse(SpiceMath.allowsExtraBite(20,20,() -> 0));
    }
}
