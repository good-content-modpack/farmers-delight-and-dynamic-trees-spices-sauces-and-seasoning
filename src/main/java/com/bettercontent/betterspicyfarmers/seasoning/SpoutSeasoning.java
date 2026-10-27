package com.bettercontent.betterspicyfarmers.seasoning;

import com.bettercontent.betterspicyfarmers.api.SpiceCatalog;
import com.bettercontent.betterspicyfarmers.sauce.SauceContent;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;

public final class SpoutSeasoning {
    private SpoutSeasoning() {}
    public static boolean food(ItemStack item) { return !item.isEmpty() && (item.isEdible() || PlacedFoodAdapters.isSupportedItem(item)); }
    public static String sauce(FluidStack fluid) {
        if(fluid.isEmpty()) return null;
        for(String id:SpiceCatalog.sauces().keySet()) if(fluid.getFluid()==SauceContent.fluid(id)) return id;
        return null;
    }
    public static boolean capacity(ItemStack item) {
        return food(item) && SeasoningNbt.read(item).filter(d -> d.totalMb()<=200).isPresent();
    }
    /** Mirrors Create's contract: mutate one input unit and exact fluid volume only on success. */
    public static ItemStack fill(int required,ItemStack input,FluidStack fluid) {
        String sauce=sauce(fluid);
        if(required!=50 || fluid.getAmount()<50 || sauce==null || !capacity(input)) return ItemStack.EMPTY;
        ItemStack output=input.copyWithCount(1);
        SeasoningNbt.write(output,SeasoningNbt.read(output).orElseThrow().add(sauce,50,SpiceCatalog.sauces()::containsKey));
        fluid.shrink(50); input.shrink(1); return output;
    }
}
