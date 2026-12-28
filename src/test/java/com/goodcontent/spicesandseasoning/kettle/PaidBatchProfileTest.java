package com.goodcontent.spicesandseasoning.kettle;

import static org.junit.jupiter.api.Assertions.*;

import com.goodcontent.spicesandseasoning.sauce.SauceComposition;
import java.util.List;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

class PaidBatchProfileTest {
    @Test void storedQuantityValidationDoesNotRecalculateRecipeOrCapturedStrength() {
        var root = new SauceComposition.Root(new SauceComposition.Fraction(1, 250), new SauceComposition.Fraction(3, 7));
        var original = new SauceComposition(Map.of("chilli", root));
        var empty = new KettleBatch.SlotInput("!empty", 1, 0);
        var paid = new KettleBatch.SlotInput("chilli", 1, 4);
        var changed = new KettleBatch.SlotInput("chilli", .5, 4);
        assertTrue(original.matchesPaidSlots(List.of(paid, empty, empty, empty, empty, empty)));
        assertFalse(original.matchesPaidSlots(List.of(changed, empty, empty, empty, empty, empty)));
        assertEquals(root, SauceComposition.read(original.save()).orElseThrow().roots().get("chilli"));
    }

    @Test void largeAdvanceSaturatesBeforeAdditionCanOverflow() {
        int end = ReservedSauceBatch.DURATION;
        assertEquals(end, ReservedSauceBatch.advanceProgress(1, Integer.MAX_VALUE));
        assertEquals(end, ReservedSauceBatch.advanceProgress(end - 1, 1));
        assertEquals(4, ReservedSauceBatch.advanceProgress(1, 3));
        assertThrows(IllegalArgumentException.class, () -> ReservedSauceBatch.advanceProgress(1, -1));
    }

    @Test void onlyExactNativeEmptySlotCanBeRepresentedWithoutAPaidItem() {
        var empty = new CompoundTag(); empty.putString("id", "minecraft:air"); empty.putByte("Count", (byte) 0);
        assertTrue(ReservedSauceBatch.canonicalEmpty(empty));
        var lostItem = empty.copy(); lostItem.putString("id", "missing_provider:reserved");
        var wrongType = empty.copy(); wrongType.putInt("Count", 0);
        var wrongCount = empty.copy(); wrongCount.putByte("Count", (byte) 1);
        var extraData = empty.copy(); extraData.put("tag", new CompoundTag());
        for (var invalid : List.of(lostItem, wrongType, wrongCount, extraData))
            assertFalse(ReservedSauceBatch.canonicalEmpty(invalid));
    }
}
