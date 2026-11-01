package com.bettercontent.betterspicyfarmers;

import com.bettercontent.betterspicyfarmers.api.SpiceCatalog;
import com.bettercontent.betterspicyfarmers.data.SpiceProfileCodec;
import com.google.gson.*;
import org.junit.jupiter.api.Test;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

/** Verifies the actual shipping resource graph, not native recipe registration or fluid transfer. */
final class SpiceResourcesTest {
    private static JsonObject json(String path) {
        try (InputStream stream = SpiceResourcesTest.class.getResourceAsStream('/' + path)) {
            assertNotNull(stream, "Missing shipping resource: " + path);
            return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (IOException ex) { throw new UncheckedIOException(ex); }
    }
    private static String own(String id) { return "better_spicy_farmers:" + id; }
    @Test void canonicalProfilesAndAllCreateRecipesConserveWaterAndIngredients() {
        var document = SpiceProfileCodec.parse(json("data/better_spicy_farmers/spice_potencies/default.json"));
        assertEquals(SpiceCatalog.defaultRoots(), document.roots());
        assertTrue(document.preparations().isEmpty());
        for (var entry : SpiceCatalog.sauces().entrySet()) {
            String id = entry.getKey(); var profile = entry.getValue();
            JsonObject recipe = json("data/better_spicy_farmers/recipes/sauce/create/" + id + ".json");
            assertEquals("create:mixing", recipe.get("type").getAsString());
            assertEquals("heated", recipe.get("heatRequirement").getAsString());
            assertEquals(1200, recipe.get("processingTime").getAsInt());
            JsonArray ingredients = recipe.getAsJsonArray("ingredients");
            Map<String, Double> actual = new TreeMap<>();
            int water = 0;
            for (JsonElement el : ingredients) {
                JsonObject ingredient = el.getAsJsonObject();
                if (ingredient.has("fluid")) {
                    assertEquals("minecraft:water", ingredient.get("fluid").getAsString());
                    water += ingredient.get("amount").getAsInt();
                } else {
                    var qualified = ingredient.get("item").getAsString();
                    assertTrue(qualified.startsWith("better_spicy_farmers:"), qualified);
                    actual.merge(qualified.substring("better_spicy_farmers:".length()), 1d, Double::sum);
                }
            }
            assertEquals(1000, water, id);
            assertEquals(profile.ingredientEquivalents(), actual, id);
            JsonArray outputs = recipe.getAsJsonArray("results");
            assertEquals(1, outputs.size(), id);
            JsonObject output = outputs.get(0).getAsJsonObject();
            assertEquals(own(id), output.get("fluid").getAsString(), id);
            assertEquals(1000, output.get("amount").getAsInt(), id);
            var conditions = recipe.getAsJsonArray("conditions");
            assertNotNull(conditions, id);
            assertTrue(conditions.toString().contains("create"), id);
        }
    }
    @Test void cinnamonVoluntaryDropsDoNotRequireSpeciesInLootContext() {
        // DT 1.4.10 voluntary contexts contain state, fertility and season factor, not SPECIES.
        // dynamictrees:seed_item dereferences that absent parameter and crashes world ticking.
        var table = json("data/better_spicy_farmers/loot_tables/trees/voluntary/cinnamon.json");
        var entry = table.getAsJsonArray("pools").get(0).getAsJsonObject()
                .getAsJsonArray("entries").get(0).getAsJsonObject();
        assertEquals("minecraft:item", entry.get("type").getAsString());
        assertEquals(own("cinnamon_seed"), entry.get("name").getAsString());
        var condition = entry.getAsJsonArray("conditions").get(0).getAsJsonObject();
        assertEquals("dynamictrees:voluntary_seed_drop_chance", condition.get("condition").getAsString());
        assertEquals(1.0, condition.get("rarity").getAsDouble());
    }
    @Test void actualDataDeclaresDietAppendAndFullSeasonalRootCoverage() {
        var spice = json("data/diet/diet/groups/spice.json");
        assertEquals(0, spice.get("default_value").getAsDouble(), "Spice must not inherit Earth");
        var suite = json("data/better_spicy_farmers/diet/suites/builtin.json");
        assertFalse(suite.get("replace").getAsBoolean());
        assertTrue(suite.getAsJsonArray("groups").toString().contains("spice"));
        for (String season : List.of("spring", "autumn")) {
            String text = json("data/sereneseasons/tags/blocks/" + season + "_crops.json").getAsJsonArray("values").toString();
            for (String plant : List.of("chilli", "black_pepper", "wasabi", "horseradish", "mustard", "ginger", "garlic", "onion", "sichuan_pepper"))
                assertTrue(text.contains(own(plant + "_plant")), season + " " + plant);
        }
        String summer = json("data/sereneseasons/tags/blocks/summer_crops.json").getAsJsonArray("values").toString();
        for (String paused : List.of("wasabi", "mustard", "garlic"))
            assertFalse(summer.contains(own(paused + "_plant")), paused);
    }
}
