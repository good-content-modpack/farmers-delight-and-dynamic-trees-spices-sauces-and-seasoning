package com.bettercontent.betterspicyfarmers.kettle;

import com.bettercontent.betterspicyfarmers.sauce.SauceContent;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.*;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.templates.FluidHandlerItemStack;

/** Exact-volume salvage, including non-bucket-sized input/output residuals. */
public final class RecoveryFlaskItem extends Item {
    public RecoveryFlaskItem() { super(new Properties().stacksTo(1)); }
    public static ItemStack containing(FluidStack fluid) {
        if (fluid.isEmpty() || fluid.getAmount() > 1000) throw new IllegalArgumentException("Salvage volume");
        ItemStack item = new ItemStack(KettleContent.RECOVERY.get());
        item.getOrCreateTag().put(FluidHandlerItemStack.FLUID_NBT_KEY,fluid.writeToNBT(new CompoundTag()));
        return item;
    }
    @Override public ICapabilityProvider initCapabilities(ItemStack stack, CompoundTag nbt) {
        return new FluidHandlerItemStack(stack,1000) {
            @Override public boolean canFillFluidType(FluidStack fluid) { return fluid.getFluid() == Fluids.WATER || SauceContent.id(fluid.getFluid()) != null; }
        };
    }
}
