package com.bettercontent.betterspicyfarmers.inference;

import com.simibubi.create.content.processing.recipe.ProcessingRecipe;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraftforge.registries.ForgeRegistries;
import java.util.*;

/** Class is touched only behind the optional Create mod gate. Fluid composition is not guessed. */
final class CreateRecipeAdapter {
    private CreateRecipeAdapter() {}
    static boolean processing(Recipe<?> recipe) { return recipe instanceof ProcessingRecipe<?>; }
    static List<ItemStack> outputs(Recipe<?> recipe) { return ((ProcessingRecipe<?>)recipe).getRollableResultsAsItemStacks(); }
    static boolean supported(Recipe<?> recipe) {
        if(!(recipe instanceof ProcessingRecipe<?> p)) return false;
        var type=ForgeRegistries.RECIPE_TYPES.getKey(recipe.getType());
        var serializer=ForgeRegistries.RECIPE_SERIALIZERS.getKey(recipe.getSerializer());
        return SerializerPolicy.create(type==null ? null : type.toString(),serializer==null ? null : serializer.toString()) && p.getFluidIngredients().isEmpty() && p.getFluidResults().isEmpty();
    }
}
