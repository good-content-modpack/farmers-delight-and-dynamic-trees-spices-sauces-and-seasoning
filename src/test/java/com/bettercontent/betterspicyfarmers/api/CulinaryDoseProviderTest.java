package com.bettercontent.betterspicyfarmers.api;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.junit.jupiter.api.Test;
import java.lang.reflect.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class CulinaryDoseProviderTest {
    private static void reset() throws Exception {
        Field providers = SpiceApi.class.getDeclaredField("DOSE_PROVIDERS"); providers.setAccessible(true);
        ((Map<?, ?>) providers.get(null)).clear();
        Field frozen = SpiceApi.class.getDeclaredField("doseProvidersFrozen"); frozen.setAccessible(true); frozen.set(null, false);
    }
    private static OptionalDouble provided() throws Exception {
        Method method = SpiceApi.class.getDeclaredMethod("providedDose", Player.class, ItemStack.class);
        method.setAccessible(true);
        try { return (OptionalDouble) method.invoke(null, null, null); }
        catch (InvocationTargetException failure) { throw (RuntimeException) failure.getCause(); }
    }
    @Test void absentProviderKeepsNativeInference() throws Exception {
        reset(); try { assertTrue(provided().isEmpty()); } finally { reset(); }
    }
    @Test void doseIsActualNotQualityScaledAndRegistrationSeals() throws Exception {
        reset(); try {
            var owner = new ResourceLocation("test", "culinary");
            SpiceApi.registerDoseProvider(owner, (p, s) -> OptionalDouble.of(.75));
            assertThrows(IllegalArgumentException.class, () -> SpiceApi.registerDoseProvider(owner, (p, s) -> OptionalDouble.of(1)));
            assertEquals(.75, provided().getAsDouble());
            assertThrows(IllegalStateException.class, () -> SpiceApi.registerDoseProvider(new ResourceLocation("test", "late"), (p, s) -> OptionalDouble.empty()));
        } finally { reset(); }
    }
    @Test void overlapAndInvalidDoseFailClosed() throws Exception {
        reset(); try {
            SpiceApi.registerDoseProvider(new ResourceLocation("test", "a"), (p, s) -> OptionalDouble.of(1));
            SpiceApi.registerDoseProvider(new ResourceLocation("test", "b"), (p, s) -> OptionalDouble.of(2));
            assertThrows(IllegalStateException.class, CulinaryDoseProviderTest::provided);
            reset();
            SpiceApi.registerDoseProvider(new ResourceLocation("test", "bad"), (p, s) -> OptionalDouble.of(Double.NaN));
            assertThrows(IllegalArgumentException.class, CulinaryDoseProviderTest::provided);
        } finally { reset(); }
    }
    public static void main(String[] args) throws Exception {
        var tests = new CulinaryDoseProviderTest();
        tests.absentProviderKeepsNativeInference(); tests.doseIsActualNotQualityScaledAndRegistrationSeals();
        tests.overlapAndInvalidDoseFailClosed();
        System.out.println("CulinaryDoseProviderTest: 3 PASS (provider resolution; not native consumption acceptance)");
    }
}
