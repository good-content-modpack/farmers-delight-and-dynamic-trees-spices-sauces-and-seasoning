package com.bettercontent.betterspicyfarmers.seasoning;

import com.bettercontent.betterspicyfarmers.api.SpiceCatalog;
import com.bettercontent.betterspicyfarmers.sauce.SauceContent;
import com.bettercontent.betterspicyfarmers.sauce.SauceComposition;
import net.minecraft.core.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.IFluidHandlerItem;

/** One crafted item consumes exactly one 50mB dose, regardless of input stack size. */
public final class SeasoningRecipe extends CustomRecipe {
    private record Match(int food, int bottle, String sauce, SauceComposition composition) {}
    public SeasoningRecipe(ResourceLocation id, CraftingBookCategory category) { super(id,category); }
    private Match find(CraftingContainer grid) {
        int food=-1,bottle=-1; String sauce=null; SauceComposition composition=null;
        for (int i=0;i<grid.getContainerSize();i++) {
            ItemStack stack=grid.getItem(i);
            if (stack.isEmpty()) continue;
            IFluidHandlerItem handler=stack.copyWithCount(1).getCapability(ForgeCapabilities.FLUID_HANDLER_ITEM).orElse(null);
            String named=null;
            if (handler != null) {
                FluidStack contents=handler.drain(SeasoningDose.DOSE_MB,IFluidHandler.FluidAction.SIMULATE);
                String id = SauceContent.id(contents.getFluid());
                if (contents.getAmount()==SeasoningDose.DOSE_MB && id!=null && SauceContent.valid(contents)
                        && stack.is(SauceContent.bottle(id))) {
                    named=id;
                    composition=SauceContent.composition(contents).orElse(null);
                }
            }
            if (named!=null) { if (bottle>=0 || stack.getCount()!=1) return null; bottle=i; sauce=named; }
            else if (stack.isEdible() || PlacedFoodAdapters.isSupportedItem(stack)) {
                if (food>=0) return null; food=i;
            } else return null;
        }
        if (food<0 || bottle<0) return null;
        var dose=SeasoningNbt.read(grid.getItem(food));
        if (dose.isEmpty() || dose.get().totalMb()>SeasoningDose.MAX_MB-SeasoningDose.DOSE_MB) return null;
        return new Match(food,bottle,sauce,composition);
    }
    @Override public boolean matches(CraftingContainer grid, Level level) { return find(grid)!=null; }
    @Override public ItemStack assemble(CraftingContainer grid, RegistryAccess registry) {
        Match match=find(grid); if (match==null) return ItemStack.EMPTY;
        ItemStack result=grid.getItem(match.food).copyWithCount(1);
        var old=SeasoningNbt.read(result).orElseThrow();
        SeasoningNbt.write(result,match.composition()==null ? old.add(match.sauce(),50,SpiceCatalog.sauces()::containsKey)
                : old.add(match.composition(),50));
        return result;
    }
    @Override public NonNullList<ItemStack> getRemainingItems(CraftingContainer grid) {
        NonNullList<ItemStack> remaining=NonNullList.withSize(grid.getContainerSize(),ItemStack.EMPTY);
        Match match=find(grid); if (match==null) return remaining;
        // Do NOT return the food's normal vessel now: it is still inside the seasoned food.
        ItemStack bottle=grid.getItem(match.bottle).copyWithCount(1);
        var handler=bottle.getCapability(ForgeCapabilities.FLUID_HANDLER_ITEM).orElseThrow(IllegalStateException::new);
        FluidStack drained=handler.drain(50,IFluidHandler.FluidAction.EXECUTE);
        if (drained.getAmount()!=50 || drained.getFluid()!=SauceContent.fluid(match.sauce()) || !SauceContent.valid(drained)
                || !SauceContent.composition(drained).equals(java.util.Optional.ofNullable(match.composition())))
            throw new IllegalStateException("Bottle drain contract changed");
        remaining.set(match.bottle,handler.getContainer());
        return remaining;
    }
    @Override public boolean canCraftInDimensions(int width,int height) { return width*height>=2; }
    @Override public RecipeSerializer<?> getSerializer() { return SeasoningContent.SERIALIZER.get(); }
}
