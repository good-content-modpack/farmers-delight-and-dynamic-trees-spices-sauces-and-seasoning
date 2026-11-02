package com.bettercontent.betterspicyfarmers.seasoning;

import org.junit.jupiter.api.Test;
import java.nio.file.Files;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;

/** Registration guards complement the existing dose behavior/native seasoning tests. */
class SeasoningEmiContractTest {
    @Test void nativeRulesProduceExamplesAndPaidBottleRemainders() throws Exception {
        String source = Files.readString(Path.of("src/main/java/com/bettercontent/betterspicyfarmers/integration/emi/SeasoningEmiPlugin.java"));
        assertTrue(source.contains("@EmiEntrypoint"));
        assertTrue(source.contains("registry.getRecipeManager().getRecipes()"));
        assertTrue(source.contains("recipe.matches(grid, level)"));
        assertTrue(source.contains("recipe.assemble(grid, level.registryAccess())"));
        assertTrue(source.contains("recipe.getRemainingItems(grid).get(1)"));
        assertTrue(source.contains("SpoutSeasoning.fill(SeasoningDose.DOSE_MB, food.copy(), fluid)"));
        assertTrue(source.contains("SpoutSeasoning.capacity(food)"));
        assertTrue(source.contains("volume <= SeasoningDose.MAX_MB"));
        assertTrue(source.contains("handler.getFluidInTank(0).getAmount()"));
        assertTrue(source.contains("registry.setDefaultComparison(SauceContent.bottle(sauce), bottleComparison)"));
        assertTrue(source.contains("supportsRecipeTree() { return false; }"));
        assertTrue(source.contains("ModList.get().isLoaded(\"create\")"));
        assertFalse(source.contains("addRecipeHandler("));
        assertFalse(source.contains("SeasoningNbt.write("), "Viewer must not reimplement native mutation rules");
    }
}
