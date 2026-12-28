package com.goodcontent.spicesandseasoning.kettle;

import java.util.Set;
import java.util.function.BiPredicate;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.templates.FluidTank;
import net.minecraftforge.items.ItemStackHandler;

/** Decode owned machine contents before installing them into the live slots or tank. */
public final class MachineSavedInputs {
    private MachineSavedInputs() {}

    public static class Inventory extends ItemStackHandler {
        private static final Set<String> STACK_KEYS = Set.of("Slot", "id", "Count", "tag", "ForgeCaps");
        private final int slots;

        public Inventory(int slots) { super(slots); this.slots = slots; }

        /** Missing data is normal for a newly placed recovery item. Invalid data stays out of all live slots. */
        public boolean loadSaved(Tag raw, BiPredicate<Integer, ItemStack> validSlot) {
            NonNullList<ItemStack> decoded = NonNullList.withSize(slots, ItemStack.EMPTY);
            stacks = NonNullList.withSize(slots, ItemStack.EMPTY);
            if (raw == null) return true;
            if (!(raw instanceof CompoundTag saved) || !saved.getAllKeys().equals(Set.of("Size", "Items"))
                    || !saved.contains("Size", Tag.TAG_INT) || saved.getInt("Size") != slots
                    || !(saved.get("Items") instanceof ListTag items) || items.size() > slots) return false;
            for (Tag entry : items) {
                if (!(entry instanceof CompoundTag item) || !STACK_KEYS.containsAll(item.getAllKeys())
                        || !item.contains("Slot", Tag.TAG_INT) || !item.contains("id", Tag.TAG_STRING)
                        || !item.contains("Count", Tag.TAG_BYTE)
                        || item.contains("tag") && !item.contains("tag", Tag.TAG_COMPOUND)
                        || item.contains("ForgeCaps") && !item.contains("ForgeCaps", Tag.TAG_COMPOUND)) return false;
                int slot = item.getInt("Slot");
                int count = item.getByte("Count");
                if (slot < 0 || slot >= slots || !decoded.get(slot).isEmpty() || count <= 0) return false;
                try {
                    ItemStack stack = ItemStack.of(item.copy());
                    if (stack.isEmpty() || stack.getCount() != count || count > Math.min(getSlotLimit(slot), stack.getMaxStackSize())
                            || !validSlot.test(slot, stack)) return false;
                    decoded.set(slot, stack);
                } catch (RuntimeException invalid) { return false; }
            }
            stacks = decoded;
            return true;
        }
    }

    public static boolean loadWater(FluidTank tank, Tag raw) {
        tank.setFluid(FluidStack.EMPTY);
        if (raw == null) return true;
        if (!(raw instanceof CompoundTag saved) || !saved.getAllKeys().equals(Set.of("FluidName", "Amount"))
                || !saved.contains("FluidName", Tag.TAG_STRING) || !saved.contains("Amount", Tag.TAG_INT)) return false;
        String id = saved.getString("FluidName");
        int amount = saved.getInt("Amount");
        if (id.equals("minecraft:empty")) return amount == 0;
        if (!id.equals("minecraft:water") || amount < 1 || amount > tank.getCapacity()) return false;
        tank.setFluid(new FluidStack(Fluids.WATER, amount));
        return true;
    }

    public static boolean optionalCompoundList(Tag raw, int maxEntries) {
        return raw == null || raw instanceof ListTag list && list.size() <= maxEntries
                && (list.isEmpty() || list.getElementType() == Tag.TAG_COMPOUND);
    }

    /** Append new invalid fields without overwriting or reinterpreting already opaque recovery data. */
    public static CompoundTag preserve(CompoundTag existing, String key, Tag raw) {
        if (raw == null) return existing;
        if (existing == null) existing = new CompoundTag();
        if (existing.contains(key)) {
            CompoundTag next = new CompoundTag();
            next.put("Previous", existing);
            existing = next;
        }
        existing.put(key, raw.copy());
        return existing;
    }

    public static CompoundTag opaque(Tag raw) {
        return raw instanceof CompoundTag compound ? compound.copy() : preserve(null, "Unreadable", raw);
    }
}
