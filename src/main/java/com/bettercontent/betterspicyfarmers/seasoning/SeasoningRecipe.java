package com.bettercontent.betterspicyfarmers.seasoning;

import com.bettercontent.betterspicyfarmers.sauce.SauceBottleItem;
import com.bettercontent.betterspicyfarmers.sauce.SauceComposition;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/** One food and one physical bottle lose precisely one splash per craft. */
public final class SeasoningRecipe extends CustomRecipe {
    private record Match(int food, int bottle, SauceComposition composition) {}
    public SeasoningRecipe(ResourceLocation id, CraftingBookCategory category) { super(id, category); }
    private Match find(CraftingContainer grid) {
        int food = -1, bottle = -1; SauceComposition composition = null;
        for (int i = 0; i < grid.getContainerSize(); i++) {
            ItemStack stack = grid.getItem(i);
            if (stack.isEmpty()) continue;
            if (stack.getItem() instanceof SauceBottleItem) {
                var contents = SauceBottleItem.read(stack);
                if (bottle >= 0 || contents.isEmpty()) return null;
                bottle = i; composition = contents.get().composition();
            } else if (stack.isEdible() || PlacedFoodAdapters.isSupportedItem(stack)) {
                if (food >= 0) return null;
                food = i;
            } else return null;
        }
        if (food < 0 || bottle < 0) return null;
        var old = SeasoningNbt.read(grid.getItem(food));
        if (old.isEmpty() || old.get().totalMb() > SeasoningDose.MAX_MB - SeasoningDose.DOSE_MB) return null;
        try { old.get().add(composition, 50); }
        catch (RuntimeException invalid) { return null; }
        return new Match(food, bottle, composition);
    }
    @Override public boolean matches(CraftingContainer grid, Level level) { return find(grid) != null; }
    @Override public ItemStack assemble(CraftingContainer grid, RegistryAccess registry) {
        Match match = find(grid); if (match == null) return ItemStack.EMPTY;
        ItemStack result = grid.getItem(match.food()).copyWithCount(1);
        SeasoningNbt.write(result, SeasoningNbt.read(result).orElseThrow().add(match.composition(), 50));
        return result;
    }
    @Override public NonNullList<ItemStack> getRemainingItems(CraftingContainer grid) {
        NonNullList<ItemStack> remaining = NonNullList.withSize(grid.getContainerSize(), ItemStack.EMPTY);
        Match match = find(grid);
        if (match != null) remaining.set(match.bottle(), SauceBottleItem.afterSplash(grid.getItem(match.bottle()), 1).orElseThrow());
        return remaining;
    }
    @Override public boolean canCraftInDimensions(int width, int height) { return width * height >= 2; }
    @Override public RecipeSerializer<?> getSerializer() { return SeasoningContent.SERIALIZER.get(); }
}
