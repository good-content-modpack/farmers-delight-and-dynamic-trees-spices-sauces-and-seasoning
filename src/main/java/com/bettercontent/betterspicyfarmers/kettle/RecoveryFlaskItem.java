package com.bettercontent.betterspicyfarmers.kettle;

import net.minecraft.nbt.Tag;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Water-only recovery for a broken unfinished batch or partial manual tank. No sauce fluid. */
public final class RecoveryFlaskItem extends Item {
    private static final String KEY = "water_mb";
    public RecoveryFlaskItem() { super(new Properties().stacksTo(1)); }
    public static ItemStack containing(int amount) {
        if (amount < 1 || amount > 1000) throw new IllegalArgumentException("Invalid recovered water");
        ItemStack stack = new ItemStack(KettleContent.RECOVERY.get());
        stack.getOrCreateTag().putInt(KEY, amount);
        return stack;
    }
    public static int water(ItemStack stack) {
        if (!stack.is(KettleContent.RECOVERY.get()) || !stack.hasTag() || !stack.getTag().getAllKeys().equals(java.util.Set.of(KEY))
                || !stack.getTag().contains(KEY, Tag.TAG_INT)) return 0;
        int amount = stack.getTag().getInt(KEY);
        return amount >= 1 && amount <= 1000 ? amount : 0;
    }
}
