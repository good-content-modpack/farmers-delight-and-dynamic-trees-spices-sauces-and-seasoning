package com.goodcontent.spicesandseasoning.kettle;

import com.goodcontent.spicesandseasoning.api.SpiceCatalog;
import com.goodcontent.spicesandseasoning.sauce.SauceBottleItem;
import com.goodcontent.spicesandseasoning.sauce.SauceComposition;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;

/** Saved physical escrow; no recipe/profile reload can change an already paid batch. */
public record ReservedSauceBatch(List<ItemStack> ingredients, ItemStack bottles, int waterMb,
                                 SauceComposition composition, List<KettleBatch.SlotInput> paidSlots,
                                 int progress, boolean finished) {
    public static final int VERSION = 2, DURATION = 1200;
    private static final KettleBatch.SlotInput EMPTY_SLOT = new KettleBatch.SlotInput("!empty", 1, 0);
    private static final Set<String> LEGACY_KEYS = Set.of("v", "ingredients", "bottles", "water_mb", "composition", "progress", "finished");
    private static final Set<String> CURRENT_KEYS = Set.of("v", "ingredients", "bottles", "water_mb", "composition", "paid_slots", "progress", "finished");
    private static final Set<String> STACK_KEYS = Set.of("id", "Count", "tag", "ForgeCaps");

    public ReservedSauceBatch {
        if (ingredients == null || ingredients.size() != 6 || paidSlots == null || paidSlots.size() != 6
                || bottles == null || !bottles.is(Items.GLASS_BOTTLE) || bottles.getCount() != 4 || bottles.hasTag()
                || waterMb != 1000 || composition == null || progress < 0 || progress > DURATION || finished != (progress == DURATION))
            throw new IllegalArgumentException("Invalid reserved batch");
        var copy = new ArrayList<ItemStack>();
        int total = 0;
        for (int i = 0; i < ingredients.size(); i++) {
            ItemStack stack = ingredients.get(i);
            var paid = paidSlots.get(i);
            if (stack == null || paid == null || stack.getCount() != paid.count()
                    || (stack.isEmpty() ? !EMPTY_SLOT.equals(paid) : stack.hasTag()))
                throw new IllegalArgumentException("Invalid reserved ingredient");
            copy.add(stack.copy());
            total += stack.getCount();
        }
        if (total == 0) throw new IllegalArgumentException("Empty reserved batch");
        ingredients = List.copyOf(copy);
        paidSlots = List.copyOf(paidSlots);
        bottles = bottles.copy();
    }
    @Override public List<ItemStack> ingredients() { return ingredients.stream().map(ItemStack::copy).toList(); }
    @Override public ItemStack bottles() { return bottles.copy(); }
    public ReservedSauceBatch advance(int delta) {
        int next = advanceProgress(progress, delta);
        return new ReservedSauceBatch(ingredients, bottles, waterMb, composition, paidSlots, next, next == DURATION);
    }
    static int advanceProgress(int progress, int delta) {
        if (delta < 0) throw new IllegalArgumentException("Negative progress");
        return progress + Math.min(delta, DURATION - progress);
    }
    public ItemStack products() {
        if (!finished) throw new IllegalStateException("Unfinished batch");
        return SauceBottleItem.full(composition, 4);
    }
    public CompoundTag save() {
        CompoundTag tag = new CompoundTag(); tag.putInt("v", VERSION);
        ListTag slots = new ListTag(), profiles = new ListTag();
        for (ItemStack ingredient : ingredients) slots.add(ingredient.save(new CompoundTag()));
        for (var paid : paidSlots) {
            CompoundTag entry = new CompoundTag();
            entry.putString("root", paid.root()); entry.putDouble("equivalent", paid.rootEquivalents()); entry.putInt("count", paid.count());
            profiles.add(entry);
        }
        tag.put("ingredients", slots); tag.put("paid_slots", profiles); tag.put("bottles", bottles.save(new CompoundTag()));
        tag.putInt("water_mb", waterMb); tag.put("composition", composition.save());
        tag.putInt("progress", progress); tag.putBoolean("finished", finished);
        return tag;
    }
    public static Optional<ReservedSauceBatch> read(CompoundTag tag) {
        int version = tag.getInt("v");
        if (!tag.contains("v", Tag.TAG_INT) || (version != 1 && version != VERSION)
                || !tag.getAllKeys().equals(version == 1 ? LEGACY_KEYS : CURRENT_KEYS)
                || !tag.contains("ingredients", Tag.TAG_LIST) || !tag.contains("bottles", Tag.TAG_COMPOUND)
                || !tag.contains("water_mb", Tag.TAG_INT) || !tag.contains("composition", Tag.TAG_COMPOUND)
                || !tag.contains("progress", Tag.TAG_INT) || !tag.contains("finished", Tag.TAG_BYTE)) return Optional.empty();
        var composition = SauceComposition.read(tag.getCompound("composition"));
        ListTag slots = tag.getList("ingredients", Tag.TAG_COMPOUND);
        ListTag profiles = tag.getList("paid_slots", Tag.TAG_COMPOUND);
        if (composition.isEmpty() || slots.size() != 6 || version == VERSION && profiles.size() != 6) return Optional.empty();
        try {
            List<ItemStack> items = new ArrayList<>();
            List<KettleBatch.SlotInput> equivalents = new ArrayList<>();
            for (int i = 0; i < slots.size(); i++) {
                ItemStack item = readOwnedStack(slots.getCompound(i), true);
                items.add(item);
                equivalents.add(version == VERSION ? readPaidSlot(profiles.getCompound(i)) : migrateSlot(item));
            }
            if (!composition.get().matchesPaidSlots(equivalents)) return Optional.empty();
            return Optional.of(new ReservedSauceBatch(items, readOwnedStack(tag.getCompound("bottles"), false),
                    tag.getInt("water_mb"), composition.get(), equivalents, tag.getInt("progress"), tag.getBoolean("finished")));
        } catch (RuntimeException invalid) { return Optional.empty(); }
    }
    private static KettleBatch.SlotInput readPaidSlot(CompoundTag tag) {
        if (!tag.getAllKeys().equals(Set.of("root", "equivalent", "count")) || !tag.contains("root", Tag.TAG_STRING)
                || !tag.contains("equivalent", Tag.TAG_DOUBLE) || !tag.contains("count", Tag.TAG_INT))
            throw new IllegalArgumentException("Invalid paid slot profile");
        return new KettleBatch.SlotInput(tag.getString("root"), tag.getDouble("equivalent"), tag.getInt("count"));
    }
    private static KettleBatch.SlotInput migrateSlot(ItemStack item) {
        if (item.isEmpty()) return EMPTY_SLOT;
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(item.getItem());
        var profile = id == null ? null : SpiceCatalog.preparations().get(id.toString());
        // Version one did not save per-slot equivalence. Only migrate a registered mapping
        // whose full batch totals can still be reconciled with the saved composition.
        if (profile == null) throw new IllegalArgumentException("Unavailable version one preparation mapping");
        return new KettleBatch.SlotInput(profile.rootId(), profile.rootEquivalents(), item.getCount());
    }
    static boolean canonicalEmpty(CompoundTag raw) {
        return raw.getAllKeys().equals(Set.of("id", "Count")) && raw.contains("id", Tag.TAG_STRING)
                && raw.getString("id").equals("minecraft:air") && raw.contains("Count", Tag.TAG_BYTE) && raw.getByte("Count") == 0;
    }
    private static ItemStack readOwnedStack(CompoundTag raw, boolean allowEmpty) {
        if (allowEmpty && canonicalEmpty(raw)) return ItemStack.EMPTY;
        if (!STACK_KEYS.containsAll(raw.getAllKeys()) || !raw.contains("id", Tag.TAG_STRING) || !raw.contains("Count", Tag.TAG_BYTE)
                || raw.getByte("Count") <= 0 || raw.contains("tag") && !raw.contains("tag", Tag.TAG_COMPOUND)
                || raw.contains("ForgeCaps") && !raw.contains("ForgeCaps", Tag.TAG_COMPOUND))
            throw new IllegalArgumentException("Invalid paid item encoding");
        ResourceLocation id = ResourceLocation.tryParse(raw.getString("id"));
        if (id == null || !ForgeRegistries.ITEMS.containsKey(id)) throw new IllegalArgumentException("Unavailable paid item");
        ItemStack stack = ItemStack.of(raw.copy());
        if (stack.isEmpty() || stack.hasTag() || stack.getCount() > Math.min(64, stack.getMaxStackSize())
                || !stack.save(new CompoundTag()).equals(raw)) throw new IllegalArgumentException("Non-round-trippable paid item");
        return stack;
    }
}
