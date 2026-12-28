package com.goodcontent.spicesandseasoning.data;

import com.goodcontent.spicesandseasoning.api.SpiceCatalog;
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
            JsonObject values = requireObject(object.get("roots"), "roots");
            if (values.size() > 64) throw new IllegalArgumentException("Too many root overrides");
            for (var entry : values.entrySet()) {
                String id = SpiceCatalog.localId(entry.getKey());
                double value = number(entry.getValue(), "roots." + id, SpiceCatalog.MAX_ROOT_POTENCY, true);
                if (!SpiceCatalog.defaultRoots().containsKey(id))
                    throw new IllegalArgumentException("Invalid root potency: " + id);
                if (roots.put(id, value) != null) throw new IllegalArgumentException("Duplicate normalized root: " + id);
            }
        }
        LinkedHashMap<String, SpiceCatalog.IngredientEquivalent> forms = new LinkedHashMap<>();
        if (object.has("preparations")) {
            JsonObject values = requireObject(object.get("preparations"), "preparations");
            if (values.size() > 256) throw new IllegalArgumentException("Too many preparation overrides");
            for (var entry : values.entrySet()) {
                String field = "preparations." + entry.getKey();
                JsonObject form = requireObject(entry.getValue(), field);
                if (!form.keySet().equals(Set.of("root", "equivalents")) || !form.get("root").isJsonPrimitive()
                        || !form.get("root").getAsJsonPrimitive().isString())
                    throw new IllegalArgumentException("Invalid preparation profile: " + field);
                double equivalent = number(form.get("equivalents"), field + ".equivalents", SpiceCatalog.MAX_PREPARATION_EQUIVALENTS, false);
                try { forms.put(entry.getKey(), new SpiceCatalog.IngredientEquivalent(form.get("root").getAsString(), equivalent)); }
                catch (IllegalArgumentException invalid) { throw new IllegalArgumentException("Invalid profile at " + field, invalid); }
            }
            SpiceCatalog.validatePreparations(forms);
        }
        SpiceCatalog.validateRoots(roots);
        return new Document(roots, forms);
    }
    private static JsonObject requireObject(JsonElement value, String field) {
        if (value == null || !value.isJsonObject()) throw new IllegalArgumentException("Expected object at " + field);
        return value.getAsJsonObject();
    }

    private static double number(JsonElement value, String field, int maximum, boolean allowZero) {
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber())
            throw new IllegalArgumentException("Expected numeric Spice value at " + field);
        BigDecimal decimal;
        try { decimal = value.getAsBigDecimal(); }
        catch (NumberFormatException invalid) { throw new IllegalArgumentException("Invalid decimal at " + field, invalid); }
        if (decimal.signum() < 0 || (!allowZero && decimal.signum() == 0) || decimal.compareTo(BigDecimal.valueOf(maximum)) > 0)
            throw new IllegalArgumentException("Out-of-range Spice value at " + field);
        double number = decimal.doubleValue();
        if (!Double.isFinite(number) || BigDecimal.valueOf(number).compareTo(decimal) != 0)
            throw new IllegalArgumentException("Unrepresentable Spice value at " + field);
        return number;
    }
}
