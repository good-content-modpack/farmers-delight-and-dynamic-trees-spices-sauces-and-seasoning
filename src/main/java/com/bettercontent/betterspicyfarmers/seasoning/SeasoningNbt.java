package com.bettercontent.betterspicyfarmers.seasoning;

import com.bettercontent.betterspicyfarmers.api.SpiceCatalog;
import com.bettercontent.betterspicyfarmers.sauce.SauceComposition;
import net.minecraft.nbt.*;
import net.minecraft.world.item.ItemStack;
import java.util.*;

public final class SeasoningNbt {
    public static final String KEY = "better_spicy_farmers:seasoning";
    private SeasoningNbt() {}
    /** Malformed owned metadata is rejected, never silently re-seasoned/overwritten. */
    public static Optional<SeasoningDose> read(ItemStack stack) {
        CompoundTag parent = stack.getTag();
        if (parent == null || !parent.contains(KEY)) return Optional.of(SeasoningDose.EMPTY);
        if (!parent.contains(KEY, Tag.TAG_COMPOUND)) return Optional.empty();
        return decode(parent.getCompound(KEY));
    }
    public static Optional<SeasoningDose> decode(CompoundTag tag) {
        if (!tag.getAllKeys().equals(Set.of("v", "sauces")) || !tag.contains("v", Tag.TAG_INT)
                || tag.getInt("v") != 1 && tag.getInt("v") != SeasoningDose.VERSION ||
                !tag.contains("sauces", Tag.TAG_LIST)) return Optional.empty();
        ListTag list = tag.getList("sauces", Tag.TAG_COMPOUND);
        if (list.isEmpty() || list.size() > 5) return Optional.empty();
        Map<String,Integer> quantities = new TreeMap<>();
        Map<String,SauceComposition> captures = new TreeMap<>();
        for (int i=0; i<list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            if (!entry.getAllKeys().equals(entry.contains("composition") ? Set.of("id", "mb", "composition") : Set.of("id", "mb"))
                    || !entry.contains("id", Tag.TAG_STRING) || !entry.contains("mb", Tag.TAG_INT)) return Optional.empty();
            String id = entry.getString("id"); int mb = entry.getInt("mb");
            if (entry.contains("composition")) {
                if (tag.getInt("v") != SeasoningDose.VERSION || !entry.contains("composition", Tag.TAG_COMPOUND)) return Optional.empty();
                var composition = SauceComposition.read(entry.getCompound("composition"));
                if (composition.isEmpty() || !id.equals(composition.get().identity())) return Optional.empty();
                captures.put(id, composition.get());
            } else if (!SpiceCatalog.sauces().containsKey(id)) return Optional.empty();
            if (quantities.putIfAbsent(id, mb) != null) return Optional.empty();
        }
        try { return Optional.of(new SeasoningDose(quantities, captures)); }
        catch (IllegalArgumentException | ArithmeticException invalid) { return Optional.empty(); }
    }
    public static void write(ItemStack stack, SeasoningDose dose) {
        if (!dose.known(SpiceCatalog.sauces()::containsKey)) throw new IllegalArgumentException("Unknown sauce");
        if (dose.totalMb() == 0) { stack.removeTagKey(KEY); return; }
        stack.getOrCreateTag().put(KEY,encode(dose));
    }
    public static CompoundTag encode(SeasoningDose dose) {
        CompoundTag tag = new CompoundTag(); tag.putInt("v", SeasoningDose.VERSION);
        ListTag entries = new ListTag();
        dose.millibuckets().forEach((id,mb) -> {
            CompoundTag entry = new CompoundTag(); entry.putString("id",id); entry.putInt("mb",mb);
            SauceComposition composition = dose.compositions().get(id);
            if (composition != null) entry.put("composition", composition.save());
            entries.add(entry);
        });
        tag.put("sauces",entries); return tag;
    }
}
