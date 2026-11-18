package com.bettercontent.betterspicyfarmers.kettle;

import com.bettercontent.betterspicyfarmers.api.SpiceCatalog;
import com.bettercontent.betterspicyfarmers.sauce.SauceBottleItem;
import com.bettercontent.betterspicyfarmers.sauce.SauceComposition;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.registries.ForgeRegistries;

/** Saved physical escrow; no recipe/profile reload can change an already paid batch. */
public record ReservedSauceBatch(List<ItemStack> ingredients, ItemStack bottles, int waterMb,
                                 SauceComposition composition, int progress, boolean finished) {
    public static final int VERSION = 1, DURATION = 1200;
    public ReservedSauceBatch {
        if (ingredients == null || ingredients.size() != 6 || bottles == null || !bottles.is(Items.GLASS_BOTTLE)
                || bottles.getCount() != 4 || bottles.hasTag() || waterMb != 1000 || composition == null
                || progress < 0 || progress > DURATION || finished != (progress == DURATION))
            throw new IllegalArgumentException("Invalid reserved batch");
        var copy = new ArrayList<ItemStack>();
        int total = 0;
        for (ItemStack stack : ingredients) {
            if (stack == null || stack.getCount() < 0 || stack.getCount() > 64 || !stack.isEmpty() && stack.hasTag())
                throw new IllegalArgumentException("Invalid reserved ingredient");
            copy.add(stack.copy());
            total += stack.getCount();
        }
        if (total == 0) throw new IllegalArgumentException("Empty reserved batch");
        ingredients = List.copyOf(copy);
        bottles = bottles.copy();
    }
    @Override public List<ItemStack> ingredients() {
        return ingredients.stream().map(ItemStack::copy).toList();
    }
    @Override public ItemStack bottles() { return bottles.copy(); }
    public ReservedSauceBatch advance(int delta) {
        if (delta < 0) throw new IllegalArgumentException("Negative progress");
        int next = Math.min(DURATION, progress + delta);
        return new ReservedSauceBatch(ingredients, bottles, waterMb, composition, next, next == DURATION);
    }
    public ItemStack products() {
        if (!finished) throw new IllegalStateException("Unfinished batch");
        return SauceBottleItem.full(composition, 4);
    }
    public CompoundTag save() {
        CompoundTag tag = new CompoundTag(); tag.putInt("v", VERSION);
        ListTag slots = new ListTag();
        for (ItemStack ingredient : ingredients) slots.add(ingredient.save(new CompoundTag()));
        tag.put("ingredients", slots); tag.put("bottles", bottles.save(new CompoundTag()));
        tag.putInt("water_mb", waterMb); tag.put("composition", composition.save());
        tag.putInt("progress", progress); tag.putBoolean("finished", finished);
        return tag;
    }
    public static Optional<ReservedSauceBatch> read(CompoundTag tag) {
        if (!tag.getAllKeys().equals(Set.of("v", "ingredients", "bottles", "water_mb", "composition", "progress", "finished"))
                || !tag.contains("v", Tag.TAG_INT) || tag.getInt("v") != VERSION
                || !tag.contains("ingredients", Tag.TAG_LIST) || !tag.contains("bottles", Tag.TAG_COMPOUND)
                || !tag.contains("water_mb", Tag.TAG_INT) || !tag.contains("composition", Tag.TAG_COMPOUND)
                || !tag.contains("progress", Tag.TAG_INT) || !tag.contains("finished", Tag.TAG_BYTE)) return Optional.empty();
        var composition = SauceComposition.read(tag.getCompound("composition"));
        ListTag slots = tag.getList("ingredients", Tag.TAG_COMPOUND);
        if (composition.isEmpty() || slots.size() != 6) return Optional.empty();
        try {
            List<ItemStack> items = new ArrayList<>();
            List<KettleBatch.SlotInput> equivalents = new ArrayList<>();
            for (Tag raw : slots) {
                ItemStack item = ItemStack.of((CompoundTag) raw);
                items.add(item);
                if (item.isEmpty()) { equivalents.add(new KettleBatch.SlotInput("!empty", 1, 0)); continue; }
                ResourceLocation id = ForgeRegistries.ITEMS.getKey(item.getItem());
                var profile = id == null ? null : SpiceCatalog.preparations().get(id.toString());
                if (profile == null || item.hasTag()) return Optional.empty();
                equivalents.add(new KettleBatch.SlotInput(profile.rootId(), profile.rootEquivalents(), item.getCount()));
            }
            java.util.Map<String, Double> capturedPotency = new java.util.TreeMap<>();
            composition.get().roots().forEach((id, root) -> capturedPotency.put(id, root.potencyAtProduction().value()));
            if (!composition.get().equals(SauceComposition.of(equivalents,
                    equivalents.stream().map(KettleBatch.SlotInput::count).toList(), capturedPotency))) return Optional.empty();
            return Optional.of(new ReservedSauceBatch(items, ItemStack.of(tag.getCompound("bottles")),
                    tag.getInt("water_mb"), composition.get(), tag.getInt("progress"), tag.getBoolean("finished")));
        } catch (RuntimeException invalid) { return Optional.empty(); }
    }
}
