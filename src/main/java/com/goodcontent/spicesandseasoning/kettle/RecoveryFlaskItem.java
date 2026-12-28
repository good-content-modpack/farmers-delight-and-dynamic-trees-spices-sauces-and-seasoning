package com.goodcontent.spicesandseasoning.kettle;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Water-only recovery for a broken unfinished batch or partial manual tank. No sauce fluid. */
public final class RecoveryFlaskItem extends Item {
    public RecoveryFlaskItem() { super(new Properties().stacksTo(1)); }
    public static ItemStack containing(int amount) {
        if (!RecoveryFlaskData.validAmount(amount)) throw new IllegalArgumentException("Invalid recovered water");
        ItemStack stack = new ItemStack(KettleContent.RECOVERY.get());
        stack.getOrCreateTag().putInt(RecoveryFlaskData.WATER, amount);
        return stack;
    }
    public static int water(ItemStack stack) {
        return stack.is(KettleContent.RECOVERY.get()) ? RecoveryFlaskData.water(stack.getTag()) : 0;
    }
}
