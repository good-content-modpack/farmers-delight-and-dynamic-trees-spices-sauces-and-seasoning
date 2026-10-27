package com.bettercontent.betterspicyfarmers.api;

import com.bettercontent.betterspicyfarmers.inference.RecipeInference;
import com.bettercontent.betterspicyfarmers.seasoning.SeasoningNbt;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;
import java.util.*;
import java.util.function.ToIntFunction;

/** One authority for intrinsic + named sauce Spice, measured per completed item serving. */
public final class SpiceApi {
    private static final Map<ResourceLocation, ToIntFunction<ItemStack>> SERVINGS = new LinkedHashMap<>();
    private SpiceApi() {}
    /** Whole/multi-serving item declaration, registered at common setup. The owner must wire
     * its native placement/extraction transaction to PlacedFoodAdapters as well; registration
     * alone does not claim compatibility with an unknown block's lifecycle.
     */
    public static synchronized void registerServingAdapter(ResourceLocation item, ToIntFunction<ItemStack> portions) {
        if (SERVINGS.putIfAbsent(Objects.requireNonNull(item),Objects.requireNonNull(portions)) != null)
            throw new IllegalArgumentException("Duplicate serving adapter: "+item);
    }
    public static synchronized boolean hasServingAdapter(ItemStack stack) {
        return SERVINGS.containsKey(ForgeRegistries.ITEMS.getKey(stack.getItem()));
    }
    public static synchronized int servings(ItemStack stack) {
        var id=ForgeRegistries.ITEMS.getKey(stack.getItem());
        var adapter=SERVINGS.get(id);
        int nativeCount=stack.getItem() instanceof net.minecraft.world.item.BlockItem block
                ? com.bettercontent.betterspicyfarmers.seasoning.PlacedFoodAdapters.remaining(block.getBlock().defaultBlockState()) : 0;
        int count=adapter == null ? Math.max(1,nativeCount) : adapter.applyAsInt(stack);
        if(count<=0 || count>64) throw new IllegalStateException("Serving adapter returned an invalid portion count");
        return count;
    }
    /** Per physical item, irrespective of stack count. No Diet calls, ever. */
    public static double resolveUnits(Player player, ItemStack stack) {
        if (stack == null || stack.isEmpty()) return 0;
        var id=ForgeRegistries.ITEMS.getKey(stack.getItem());
        var profile=id==null ? Optional.<SpiceCatalog.IngredientEquivalent>empty() : SpiceCatalog.ingredient(id.toString());
        double intrinsic=profile.map(SpiceCatalog.IngredientEquivalent::units).orElseGet(() -> RecipeInference.units(player,stack));
        double sauce=SeasoningNbt.read(stack).map(d -> d.units(s -> SpiceCatalog.sauce(s).unitsPerMb())).orElse(0D);
        double result=intrinsic*com.bettercontent.betterspicyfarmers.seasoning.ServingContext.intrinsicFraction(stack)+sauce;
        return Double.isFinite(result) && result >= 0 ? result : 0;
    }
    public static boolean isSpicy(Player player, ItemStack stack) { return resolveUnits(player,stack)>0; }
}
