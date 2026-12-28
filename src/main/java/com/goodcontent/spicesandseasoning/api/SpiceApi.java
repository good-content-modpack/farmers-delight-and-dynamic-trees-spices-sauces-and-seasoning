package com.goodcontent.spicesandseasoning.api;

import com.goodcontent.spicesandseasoning.inference.RecipeInference;
import com.goodcontent.spicesandseasoning.seasoning.SeasoningNbt;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;
import java.util.*;
import java.util.function.ToIntFunction;

/** One authority for intrinsic + named sauce Spice, measured per completed item serving. */
public final class SpiceApi {
    private static final Map<ResourceLocation, ToIntFunction<ItemStack>> SERVINGS = new LinkedHashMap<>();
    private static final Map<ResourceLocation, java.util.function.BiFunction<Player, ItemStack, OptionalDouble>> DOSE_PROVIDERS = new LinkedHashMap<>();
    private static boolean doseProvidersFrozen;
    private SpiceApi() {}
    /** Setup-only canonical per-portion dose override. Include intrinsic AND sauce units,
     * divided by actual yield; never multiply by food quality. No consumption side effects.
     * Null player is allowed for display/preflight. Empty means retain native inference. */
    public static synchronized void registerDoseProvider(ResourceLocation owner,
            java.util.function.BiFunction<Player, ItemStack, OptionalDouble> provider) {
        if (doseProvidersFrozen) throw new IllegalStateException("Spice dose registration has closed");
        if (DOSE_PROVIDERS.putIfAbsent(Objects.requireNonNull(owner), Objects.requireNonNull(provider)) != null)
            throw new IllegalArgumentException("Duplicate Spice dose provider: " + owner);
    }
    private static synchronized OptionalDouble providedDose(Player player, ItemStack stack) {
        doseProvidersFrozen = true;
        OptionalDouble result = OptionalDouble.empty();
        for (var provider : DOSE_PROVIDERS.values()) {
            var candidate = Objects.requireNonNull(provider.apply(player, stack));
            if (candidate.isEmpty()) continue;
            if (result.isPresent()) throw new IllegalStateException("Overlapping Spice dose providers");
            double value = candidate.getAsDouble();
            if (!Double.isFinite(value) || value < 0) throw new IllegalArgumentException("Invalid Spice dose");
            result = candidate;
        }
        return result;
    }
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
    public static synchronized boolean hasValidServingAdapter(ItemStack stack) {
        var adapter = SERVINGS.get(ForgeRegistries.ITEMS.getKey(stack.getItem()));
        return adapter != null && com.goodcontent.spicesandseasoning.seasoning.PortionLedger.supportsCount(adapter.applyAsInt(stack));
    }
    public static synchronized int servings(ItemStack stack) {
        var id=ForgeRegistries.ITEMS.getKey(stack.getItem());
        var adapter=SERVINGS.get(id);
        int nativeCount=stack.getItem() instanceof net.minecraft.world.item.BlockItem block
                ? com.goodcontent.spicesandseasoning.seasoning.PlacedFoodAdapters.remaining(block.getBlock().defaultBlockState()) : 0;
        int count=adapter == null ? Math.max(1,nativeCount) : adapter.applyAsInt(stack);
        if(!com.goodcontent.spicesandseasoning.seasoning.PortionLedger.supportsCount(count))
            throw new IllegalStateException("Serving adapter returned an invalid portion count");
        return count;
    }
    /** Per physical item, irrespective of stack count. No Diet calls, ever. */
    public static double resolveUnits(Player player, ItemStack stack) {
        if (stack == null || stack.isEmpty()) return 0;
        var provided = providedDose(player, stack);
        if (provided.isPresent()) return provided.getAsDouble();
        var id=ForgeRegistries.ITEMS.getKey(stack.getItem());
        var profile=id==null ? Optional.<SpiceCatalog.IngredientEquivalent>empty() : SpiceCatalog.ingredient(id.toString());
        double intrinsic=profile.map(SpiceCatalog.IngredientEquivalent::units).orElseGet(() -> RecipeInference.units(player,stack));
        double sauce=SeasoningNbt.read(stack).map(d -> d.units(s -> SpiceCatalog.sauce(s).unitsPerMb())).orElse(0D);
        double result=intrinsic*com.goodcontent.spicesandseasoning.seasoning.ServingContext.intrinsicFraction(stack)+sauce;
        return Double.isFinite(result) && result >= 0 ? result : 0;
    }
    public static boolean isSpicy(Player player, ItemStack stack) { return resolveUnits(player,stack)>0; }
}
