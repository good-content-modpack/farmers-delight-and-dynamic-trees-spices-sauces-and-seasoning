package com.bettercontent.betterspicyfarmers.sauce;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.*;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.templates.FluidHandlerItemStack;

/** Unstackable 250 mB bottle. Missing payload means a newly crafted full bottle;
 * depleted handlers swap to vanilla glass, so empty never silently refills. */
public final class SauceBottleItem extends Item {
    private final String sauce;
    public SauceBottleItem(String sauce) { super(new Properties().stacksTo(1)); this.sauce = sauce; }
    public String sauceId() { return sauce; }
    public static ItemStack create(String id, int amount) {
        if (amount < 0 || amount > 250) throw new IllegalArgumentException("Bottle volume");
        if (amount == 0) return new ItemStack(Items.GLASS_BOTTLE);
        if (id.equals(SauceContent.MIXED)) throw new IllegalArgumentException("Mixture requires a captured composition");
        ItemStack stack = new ItemStack(SauceContent.bottle(id));
        stack.getOrCreateTag().put(FluidHandlerItemStack.FLUID_NBT_KEY, new FluidStack(SauceContent.fluid(id), amount).writeToNBT(new CompoundTag()));
        return stack;
    }
    public static ItemStack fromFluid(FluidStack fluid) {
        if (fluid.getAmount() < 1 || fluid.getAmount() > 250 || !SauceContent.valid(fluid))
            throw new IllegalArgumentException("Invalid bottled sauce");
        String id = SauceContent.id(fluid.getFluid());
        ItemStack bottle = new ItemStack(SauceContent.bottle(id));
        bottle.getOrCreateTag().put(FluidHandlerItemStack.FLUID_NBT_KEY,
                fluid.writeToNBT(new CompoundTag()));
        return bottle;
    }
    @Override public ICapabilityProvider initCapabilities(ItemStack stack, CompoundTag nbt) {
        return new FluidHandlerItemStack.SwapEmpty(stack, new ItemStack(Items.GLASS_BOTTLE), 250) {
            @Override public FluidStack getFluid() {
                // An absent tag is the item default, not a separately mutable shadow tank.
                if (!(container.getItem() instanceof SauceBottleItem)) return FluidStack.EMPTY;
                if (!container.getOrCreateTag().contains(FLUID_NBT_KEY))
                    return sauce.equals(SauceContent.MIXED) ? FluidStack.EMPTY : new FluidStack(SauceContent.fluid(sauce), 250);
                FluidStack fluid = super.getFluid();
                if (fluid.isEmpty() || fluid.getAmount() > 250 || fluid.getFluid() != SauceContent.fluid(sauce)
                        || !SauceContent.valid(fluid)) return FluidStack.EMPTY;
                return fluid;
            }
            @Override public boolean canFillFluidType(FluidStack fluid) {
                if (!(container.getItem() instanceof SauceBottleItem) || fluid.getFluid() != SauceContent.fluid(sauce)
                        || !SauceContent.valid(fluid)) return false;
                FluidStack current = getFluid();
                return current.isEmpty() && (sauce.equals(SauceContent.MIXED) || !container.hasTag())
                        || !current.isEmpty() && current.isFluidEqual(fluid);
            }
        };
    }
}
