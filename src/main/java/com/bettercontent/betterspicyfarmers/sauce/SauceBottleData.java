package com.bettercontent.betterspicyfarmers.sauce;

import java.util.Optional;
import java.util.Set;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/** Pure bounded item-payload codec, usable without initializing game registries. */
public final class SauceBottleData {
    public static final int VERSION = 1, MAX_DOSES = 5;
    private SauceBottleData() {}
    public record Contents(SauceComposition composition, int remainingDoses) {
        public Contents {
            if (composition == null || remainingDoses < 1 || remainingDoses > MAX_DOSES)
                throw new IllegalArgumentException("Invalid bottle contents");
        }
    }
    public static CompoundTag encode(Contents contents) {
        CompoundTag tag = new CompoundTag(); tag.putInt("v", VERSION);
        tag.putInt("remaining_doses", contents.remainingDoses());
        tag.put("composition", contents.composition().save()); return tag;
    }
    public static Optional<Contents> decode(CompoundTag tag) {
        if (!tag.getAllKeys().equals(Set.of("v", "remaining_doses", "composition"))
                || !tag.contains("v", Tag.TAG_INT) || tag.getInt("v") != VERSION
                || !tag.contains("remaining_doses", Tag.TAG_INT)
                || !tag.contains("composition", Tag.TAG_COMPOUND)) return Optional.empty();
        var composition = SauceComposition.read(tag.getCompound("composition"));
        int doses = tag.getInt("remaining_doses");
        return composition.isPresent() && doses >= 1 && doses <= MAX_DOSES
                ? Optional.of(new Contents(composition.get(), doses)) : Optional.empty();
    }
}
