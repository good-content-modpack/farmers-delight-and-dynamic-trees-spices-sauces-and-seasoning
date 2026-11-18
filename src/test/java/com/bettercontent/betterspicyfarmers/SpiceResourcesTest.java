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
    @Test void canonicalProfilesAndBottleMachineRecipes() {
        var document = SpiceProfileCodec.parse(json("data/better_spicy_farmers/spice_potencies/default.json"));
        assertEquals(SpiceCatalog.defaultRoots(), document.roots());
        assertTrue(document.preparations().isEmpty());
        var kettle = json("data/better_spicy_farmers/recipes/kettle/kettle.json");
        assertEquals("I I/IBI/III", String.join("/", kettle.getAsJsonArray("pattern").asList().stream()
                .map(JsonElement::getAsString).toList()));
        assertEquals(own("kettle"), kettle.getAsJsonObject("result").get("item").getAsString());
        for (String id : List.of("automatic_sauce_maker", "saucer")) {
            var recipe = json("data/better_spicy_farmers/recipes/" + id + ".json");
            assertEquals("minecraft:crafting_shaped", recipe.get("type").getAsString());
            assertEquals(own(id), recipe.getAsJsonObject("result").get("item").getAsString());
            assertEquals("forge:mod_loaded", recipe.getAsJsonArray("conditions").get(0).getAsJsonObject().get("type").getAsString());
            assertEquals("create", recipe.getAsJsonArray("conditions").get(0).getAsJsonObject().get("modid").getAsString());
        }
        assertEquals(14, SpiceCatalog.sauces().size(), "Named templates remain, not fluid registries");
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
