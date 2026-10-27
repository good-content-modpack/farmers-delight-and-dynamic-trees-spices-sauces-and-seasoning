package com.bettercontent.betterspicyfarmers;

import com.bettercontent.betterspicyfarmers.api.SpiceCatalog;
import com.bettercontent.betterspicyfarmers.data.SpiceProfileCodec;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.util.Map;

final class SpiceProfileCodecTest {
    private static SpiceProfileCodec.Document parse(String json) { return SpiceProfileCodec.parse(JsonParser.parseString(json)); }
    @Test void defaultDocumentAndOverlay() {
        var baseline = parse("{\"version\":1,\"roots\":{\"chilli\":1,\"garlic\":0.1}}");
        assertEquals(1, baseline.roots().get("chilli"));
        assertTrue(baseline.preparations().isEmpty());
        var overlay = parse("{\"version\":1,\"roots\":{\"garlic\":0.25},\"preparations\":{\"othermod:fermented_garlic\":{\"root\":\"garlic\",\"equivalents\":0.5}}}");
        assertEquals(.5, overlay.preparations().get("othermod:fermented_garlic").rootEquivalents());
        var roots = SpiceCatalog.roots(); var forms = SpiceCatalog.preparations();
        SpiceCatalog.configureProfiles(overlay.roots(), overlay.preparations());
        try {
            assertEquals(.125, SpiceCatalog.ingredient("othermod:fermented_garlic").orElseThrow().units());
            assertEquals(.25, SpiceCatalog.units("garlic"));
            assertEquals(1, SpiceCatalog.ingredient("garlic").orElseThrow().rootEquivalents());
        } finally { SpiceCatalog.resetDefaults(); }
        assertEquals(roots, SpiceCatalog.roots()); assertEquals(forms, SpiceCatalog.preparations());
    }
    @Test void rejectMalformedSchemaBeforePublication() {
        var roots = SpiceCatalog.roots(); var forms = SpiceCatalog.preparations();
        for (String json : new String[]{"[]", "{}", "{\"version\":1.1}", "{\"version\":2}",
                "{\"version\":1,\"unknown\":4}", "{\"version\":1,\"roots\":[]}",
                "{\"version\":1,\"roots\":{\"chilli\":\"1\"}}",
                "{\"version\":1,\"roots\":{\"minecraft:chilli\":2}}",
                "{\"version\":1,\"roots\":{\"garlic\":-1}}",
                "{\"version\":1,\"roots\":{\"chilli\":1001}}",
                "{\"version\":1,\"roots\":{\"chilli\":1,\"better_spicy_farmers:chilli\":1}}",
                "{\"version\":1,\"preparations\":{\"bad\":{\"root\":\"garlic\",\"equivalents\":1}}}",
                "{\"version\":1,\"preparations\":{\"foo:bar\":{\"root\":\"missing\",\"equivalents\":1}}}",
                "{\"version\":1,\"preparations\":{\"foo:bar\":{\"root\":\"garlic\",\"equivalents\":0}}}",
                "{\"version\":1,\"preparations\":{\"foo:bar\":{\"root\":\"garlic\",\"equivalents\":1,\"extra\":4}}}",
                "{\"version\":1,\"preparations\":{\"better_spicy_farmers:garlic\":{\"root\":\"onion\",\"equivalents\":1}}}"}) {
            assertThrows(RuntimeException.class, () -> {
                var doc = parse(json);
                SpiceCatalog.configureProfiles(doc.roots(), doc.preparations());
            }, json);
            assertSame(roots, SpiceCatalog.roots(), json);
            assertSame(forms, SpiceCatalog.preparations(), json);
        }
    }
    @Test void successfulAtomicPublicationOrNoChange() {
        var roots = SpiceCatalog.roots(); var forms = SpiceCatalog.preparations();
        assertThrows(IllegalArgumentException.class, () -> SpiceCatalog.configureProfiles(Map.of("onion", .2),
                Map.of("bad", new SpiceCatalog.IngredientEquivalent("onion", .5))));
        assertSame(roots, SpiceCatalog.roots()); assertSame(forms, SpiceCatalog.preparations());
    }
}
