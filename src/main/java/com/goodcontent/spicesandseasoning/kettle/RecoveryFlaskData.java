package com.goodcontent.spicesandseasoning.kettle;

import java.util.Set;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/** Quantity codec independent of item registry and anvil UI. */
final class RecoveryFlaskData {
    static final String WATER = "water_mb";
    private static final Set<String> KEYS = Set.of(WATER, "display", "RepairCost");
    private static final Set<String> NAME = Set.of("Name");

    private RecoveryFlaskData() {}

    static boolean validAmount(int amount) { return amount >= 1 && amount <= 1000; }

    static int water(CompoundTag tag) {
        if (tag == null || !KEYS.containsAll(tag.getAllKeys()) || !tag.contains(WATER, Tag.TAG_INT)) return 0;
        if (tag.contains("RepairCost") && (!tag.contains("RepairCost", Tag.TAG_INT) || tag.getInt("RepairCost") < 0)) return 0;
        if (tag.contains("display") && (!(tag.get("display") instanceof CompoundTag display)
                || !display.isEmpty() && (!display.getAllKeys().equals(NAME) || !display.contains("Name", Tag.TAG_STRING)))) return 0;
        int amount = tag.getInt(WATER);
        return validAmount(amount) ? amount : 0;
    }
}
