package com.goodcontent.spicesandseasoning.kettle;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class MachineSavedInputShapeTest {
    @Test void quarantinedBatchKeepsItsExactValueAndTypeAcrossCopies() {
        var malformed = new CompoundTag();
        malformed.putString("unreadable", "not the same as a string tag");
        for (Tag raw : new Tag[]{StringTag.valueOf("bad escrow"), malformed}) {
            var opaque = MachineSavedInputs.preserve(null, "Batch", raw);
            var saved = new CompoundTag();
            saved.put("Corrupt", opaque.copy());
            var reloaded = MachineSavedInputs.opaque(saved.get("Corrupt"));
            assertEquals(raw.getId(), reloaded.get("Batch").getId());
            assertEquals(raw, reloaded.get("Batch"));
        }
    }

    @Test void ghostPayloadDistinguishesAbsentEmptyAndWrongKinds() {
        var empty = new ListTag();
        var wrongElements = new ListTag();
        wrongElements.add(StringTag.valueOf("invalid ghost"));
        var compoundEntries = new ListTag();
        compoundEntries.add(new CompoundTag());
        assertTrue(MachineSavedInputs.optionalCompoundList(null, 6));
        assertTrue(MachineSavedInputs.optionalCompoundList(empty, 6));
        assertTrue(MachineSavedInputs.optionalCompoundList(compoundEntries, 6));
        for (Tag invalid : new Tag[]{StringTag.valueOf("invalid ghost"), wrongElements}) {
            assertFalse(MachineSavedInputs.optionalCompoundList(invalid, 6));
            assertEquals(invalid, MachineSavedInputs.preserve(null, "Ghost", invalid).get("Ghost"));
        }
    }

    @Test void renamedFlaskRetainsItsExactTypedWaterQuantity() {
        var flask = new CompoundTag();
        flask.putInt("water_mb", 250);
        var display = new CompoundTag();
        display.putString("Name", "{\"text\":\"Left over\"}");
        flask.put("display", display);
        flask.putInt("RepairCost", 2);
        assertEquals(250, RecoveryFlaskData.water(flask.copy()));
        var unrenamed = flask.copy();
        unrenamed.remove("display");
        assertEquals(250, RecoveryFlaskData.water(unrenamed));
        for (int invalid : new int[]{0, -1, 1001}) {
            unrenamed.putInt("water_mb", invalid);
            assertEquals(0, RecoveryFlaskData.water(unrenamed));
        }
        flask.putLong("water_mb", 250);
        assertEquals(0, RecoveryFlaskData.water(flask));
        flask.putInt("water_mb", 250);
        flask.putString("unexpected", "anything");
        assertEquals(0, RecoveryFlaskData.water(flask));
    }
}
