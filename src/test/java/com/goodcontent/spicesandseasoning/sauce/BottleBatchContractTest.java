package com.goodcontent.spicesandseasoning.sauce;

import com.goodcontent.spicesandseasoning.api.SpiceCatalog;
import com.goodcontent.spicesandseasoning.kettle.KettleBatch;
import java.util.List;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Pure codecs/equivalence; physical ItemStacks and world transactions require native tests. */
public class BottleBatchContractTest {
    private static SauceComposition composition() {
        return SauceComposition.of(List.of(new KettleBatch.SlotInput("chilli", 1, 2),
                new KettleBatch.SlotInput("garlic", .5, 2), new KettleBatch.SlotInput("!empty", 1, 0),
                new KettleBatch.SlotInput("!empty", 1, 0), new KettleBatch.SlotInput("!empty", 1, 0),
                new KettleBatch.SlotInput("!empty", 1, 0)), List.of(2, 2, 0, 0, 0, 0), SpiceCatalog.roots());
    }
    @Test void canonicalAndCaptured() {
        var left = composition();
        var reversed = SauceComposition.of(List.of(new KettleBatch.SlotInput("garlic", .5, 2),
                new KettleBatch.SlotInput("chilli", 1, 2), new KettleBatch.SlotInput("!empty", 1, 0),
                new KettleBatch.SlotInput("!empty", 1, 0), new KettleBatch.SlotInput("!empty", 1, 0),
                new KettleBatch.SlotInput("!empty", 1, 0)), List.of(2, 2, 0, 0, 0, 0), SpiceCatalog.roots());
        assertEquals(left, reversed);
        assertEquals(left.identity(), reversed.identity());
        var captured = left.unitsPerMb();
        SpiceCatalog.configure(Map.of("chilli", 42d));
        try { assertEquals(captured, left.unitsPerMb()); assertNotEquals(left, composition()); }
        finally { SpiceCatalog.resetDefaults(); }
        assertEquals(left, SauceComposition.read(left.save()).orElseThrow());
    }
    @Test void persistedPotencyAndAggregateConcentrationCannotExceedPhysicalProduction() {
        var slot = new KettleBatch.SlotInput("chilli", SpiceCatalog.MAX_PREPARATION_EQUIVALENTS, 64);
        var other = new KettleBatch.SlotInput("garlic", SpiceCatalog.MAX_PREPARATION_EQUIVALENTS, 64);
        var ceiling = SauceComposition.of(List.of(slot, slot, slot, other, other, other),
                List.of(64, 64, 64, 64, 64, 64), Map.of("chilli", 1_000.0, "garlic", 1_000.0));
        var full = new SauceBottleData.Contents(ceiling, 5);
        assertEquals(full, SauceBottleData.decode(SauceBottleData.encode(full)).orElseThrow());

        var inflatedStrength = SauceBottleData.encode(full);
        var root = inflatedStrength.getCompound("composition").getList("roots", 10).getCompound(0);
        root.putLong("pn", root.getLong("pn") + 1);
        assertTrue(SauceBottleData.decode(inflatedStrength).isEmpty());

        var inflatedQuantity = SauceBottleData.encode(full);
        root = inflatedQuantity.getCompound("composition").getList("roots", 10).getCompound(0);
        root.putLong("n", root.getLong("n") + 1);
        assertTrue(SauceBottleData.decode(inflatedQuantity).isEmpty());
    }

    @Test void persistedSeasoningRequiresACompleteNonemptyCapture() {
        var composition = composition();
        var valid = com.goodcontent.spicesandseasoning.seasoning.SeasoningDose.EMPTY.add(composition, 50);
        assertEquals(valid, com.goodcontent.spicesandseasoning.seasoning.SeasoningNbt.decode(
                com.goodcontent.spicesandseasoning.seasoning.SeasoningNbt.encode(valid)).orElseThrow());
        var incomplete = new com.goodcontent.spicesandseasoning.seasoning.SeasoningDose(valid.millibuckets());
        assertThrows(IllegalArgumentException.class,
                () -> com.goodcontent.spicesandseasoning.seasoning.SeasoningNbt.encode(incomplete));
        assertThrows(IllegalArgumentException.class,
                () -> com.goodcontent.spicesandseasoning.seasoning.SeasoningNbt.encode(
                        com.goodcontent.spicesandseasoning.seasoning.SeasoningDose.EMPTY));
    }

    @Test void reducibleIntermediateRatiosDoNotDependOnSlotGrouping() {
        double potency = 3071.999999999995;
        var recipe = Map.of("chilli", 1.0);
        var empty = new KettleBatch.SlotInput("!empty", 1, 0);
        var combined = SauceComposition.of(List.of(new KettleBatch.SlotInput("chilli", potency, 8),
                empty, empty, empty, empty, empty), List.of(8, 0, 0, 0, 0, 0), recipe);
        var split = SauceComposition.of(List.of(new KettleBatch.SlotInput("chilli", potency, 4),
                new KettleBatch.SlotInput("chilli", potency, 4), empty, empty, empty, empty),
                List.of(4, 4, 0, 0, 0, 0), recipe);
        assertEquals(combined, split);
        assertEquals(combined, SauceComposition.read(combined.save()).orElseThrow());
        assertEquals(new SauceComposition.Fraction(1, 1), new SauceComposition.Fraction(Long.MAX_VALUE, Long.MAX_VALUE));
    }

    @Test void malformedPayloadNeverRefills() {
        var value = new SauceBottleData.Contents(composition(), 5);
        var tag = SauceBottleData.encode(value);
        assertEquals(value, SauceBottleData.decode(tag).orElseThrow());
        for (int amount : new int[]{0, -1, 6, Integer.MAX_VALUE}) {
            CompoundTag broken = tag.copy(); broken.putInt("remaining_doses", amount);
            assertTrue(SauceBottleData.decode(broken).isEmpty());
        }
        CompoundTag broken = tag.copy(); broken.putInt("v", 2);
        assertTrue(SauceBottleData.decode(broken).isEmpty());
        broken = tag.copy(); broken.putString("extra", "sauce");
        assertTrue(SauceBottleData.decode(broken).isEmpty());
        broken = tag.copy(); broken.remove("composition");
        assertTrue(SauceBottleData.decode(broken).isEmpty());
        broken = tag.copy();
        var malformedComposition = broken.getCompound("composition");
        malformedComposition.putDouble("v", malformedComposition.getInt("v") + 0.5D);
        assertTrue(SauceComposition.read(malformedComposition).isEmpty());
        assertTrue(SauceBottleData.decode(broken).isEmpty());
        broken = tag.copy(); broken.getCompound("composition").getList("roots", 10).getCompound(0).putLong("d", 0);
        assertTrue(SauceBottleData.decode(broken).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> new SauceBottleData.Contents(composition(), 0));
    }
}
