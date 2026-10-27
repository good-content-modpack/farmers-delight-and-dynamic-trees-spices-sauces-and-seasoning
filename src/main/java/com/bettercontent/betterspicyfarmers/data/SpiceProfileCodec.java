package com.bettercontent.betterspicyfarmers.data;

import com.bettercontent.betterspicyfarmers.api.SpiceCatalog;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/** Registry-independent schema validation; parsing never changes live game settings. */
public final class SpiceProfileCodec {
    private SpiceProfileCodec() {}
    public record Document(Map<String, Double> roots, Map<String, SpiceCatalog.IngredientEquivalent> preparations) {
        public Document { roots = Map.copyOf(roots); preparations = Map.copyOf(preparations); }
    }
    public static Document parse(JsonElement json) {
        if (json == null || !json.isJsonObject()) throw new IllegalArgumentException("Spice document must be an object");
        JsonObject object = json.getAsJsonObject();
        for (String key : object.keySet()) if (!Set.of("version", "roots", "preparations").contains(key))
            throw new IllegalArgumentException("Unknown Spice document field: " + key);
        JsonElement version = object.get("version");
        if (version == null || !version.isJsonPrimitive() || !version.getAsJsonPrimitive().isNumber()
                || version.getAsBigDecimal().compareTo(BigDecimal.valueOf(SpiceCatalog.VERSION)) != 0)
            throw new IllegalArgumentException("Unsupported Spice schema");
        LinkedHashMap<String, Double> roots = new LinkedHashMap<>();
        if (object.has("roots")) {
            JsonObject values = object.getAsJsonObject("roots");
            if (values.size() > 64) throw new IllegalArgumentException("Too many root overrides");
            for (var entry : values.entrySet()) {
                String id = SpiceCatalog.localId(entry.getKey());
                double value = number(entry.getValue());
                if (!SpiceCatalog.defaultRoots().containsKey(id) || value < 0 || value > 1_000)
                    throw new IllegalArgumentException("Invalid root potency: " + id);
                if (roots.put(id, value) != null) throw new IllegalArgumentException("Duplicate normalized root: " + id);
            }
        }
        LinkedHashMap<String, SpiceCatalog.IngredientEquivalent> forms = new LinkedHashMap<>();
        if (object.has("preparations")) {
            JsonObject values = object.getAsJsonObject("preparations");
            if (values.size() > 256) throw new IllegalArgumentException("Too many preparation overrides");
            for (var entry : values.entrySet()) {
                JsonObject form = entry.getValue().getAsJsonObject();
                if (!form.keySet().equals(Set.of("root", "equivalents")) || !form.get("root").isJsonPrimitive()
                        || !form.get("root").getAsJsonPrimitive().isString())
                    throw new IllegalArgumentException("Invalid preparation profile: " + entry.getKey());
                forms.put(entry.getKey(), new SpiceCatalog.IngredientEquivalent(form.get("root").getAsString(), number(form.get("equivalents"))));
            }
            SpiceCatalog.validatePreparations(forms);
        }
        return new Document(roots, forms);
    }
    private static double number(JsonElement value) {
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber())
            throw new IllegalArgumentException("Expected numeric Spice value");
        double number = value.getAsDouble();
        if (!Double.isFinite(number)) throw new IllegalArgumentException("Nonfinite Spice value");
        return number;
    }
}
