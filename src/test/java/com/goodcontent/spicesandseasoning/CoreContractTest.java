package com.goodcontent.spicesandseasoning;

import static org.junit.jupiter.api.Assertions.*;

import com.goodcontent.spicesandseasoning.core.SpiceMath;
import org.junit.jupiter.api.Test;

final class CoreContractTest {
    @Test void productionCatalogueAndBalanceContract() { CoreContractMain.main(new String[0]); }

    @Test void invalidLegacyFoodStateHonorsVanillaDenialWithoutResolvingServing() {
        assertFalse(SpiceMath.allowsExtraBite(40, 3, () -> fail("legacy hunger resolved dose")));
        assertFalse(SpiceMath.allowsExtraBite(20, Float.NaN, () -> fail("invalid saturation resolved dose")));
        assertFalse(SpiceMath.allowsExtraBite(20, -1, () -> fail("negative saturation resolved dose")));
        assertFalse(SpiceMath.allowsExtraBite(20, 20, () -> 0));
        assertTrue(SpiceMath.allowsExtraBite(20, 10, () -> 0));
        assertTrue(SpiceMath.allowsExtraBite(20, 20, () -> 1));
    }
}
