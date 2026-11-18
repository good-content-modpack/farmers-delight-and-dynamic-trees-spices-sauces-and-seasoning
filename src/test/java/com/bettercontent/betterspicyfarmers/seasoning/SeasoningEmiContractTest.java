package com.bettercontent.betterspicyfarmers.seasoning;

import org.junit.jupiter.api.Test;
import java.nio.file.Files;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;

/** Source inspection complements actual native recipe registration and viewer UI checks. */
class SeasoningEmiContractTest {
    @Test void viewerUsesActuallyAssembledBottleRecipeWithoutFluidOrSpout() throws Exception {
        String source = Files.readString(Path.of("src/main/java/com/bettercontent/betterspicyfarmers/integration/emi/SeasoningEmiPlugin.java"));
        assertTrue(source.contains("@EmiEntrypoint"));
        assertTrue(source.contains("registry.getRecipeManager().getRecipes()"));
        assertTrue(source.contains("recipe.matches(grid, level)"));
        assertTrue(source.contains("recipe.assemble(grid, level.registryAccess())"));
        assertTrue(source.contains("SauceBottleItem.full(composition, 1)"));
        assertTrue(source.contains("for (int doses = 1; doses <= 5; doses++)"), "All physical bottle states must be shown");
        assertTrue(source.contains("recipe.getRemainingItems(grid).get(1)"), "The native recipe computes glass/partial remainder");
        assertTrue(source.contains("PlacedFoodAdapters.isSupportedItem(food)"), "Supported non-edible placed food is visible");
        assertTrue(source.contains("registry.addRecipe(batch)"), "The maker category must not be empty");
        assertTrue(source.contains("KettleBatch.plan(slots, profile.ingredientEquivalents())"), "Batch ingredient debits use real planning");
        assertTrue(source.contains("EmiStack.of(Fluids.WATER, KettleBatch.VOLUME)"));
        assertTrue(source.contains("EmiStack.of(Items.GLASS_BOTTLE, 4)"));
        assertTrue(source.contains("CreateWorkstations.register(registry, making, seasoning)"));
        assertTrue(source.contains("supportsRecipeTree() { return false; }"));
        assertFalse(source.contains("SpoutSeasoning"));
        assertFalse(source.contains("SauceContent.fluid"));
        assertFalse(source.contains("SeasoningNbt.write("), "Viewer must not reimplement native mutation rules");
    }
}
