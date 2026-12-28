package com.goodcontent.spicesandseasoning.api;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/** Authoritative, version-one ingredient equivalents and immutable named sauce identities.
 * One equivalent is a standardized whole ingredient, not one arbitrary cut piece.
 * Server data may replace root potencies atomically; recipes retain their quantities.
 */
public final class SpiceCatalog {
    public static final String MOD_ID = "spices_and_seasoning";
    public static final int VERSION = 1;
    public static final int BATCH_MB = 1_000;
    public static final int BOTTLE_MB = 250;
    public static final int APPLICATION_MB = 50;
    public static final int MAX_SEASONING_MB = 250;
    public static final int MAX_ROOT_POTENCY = 1_000;
    public static final int MAX_PREPARATION_EQUIVALENTS = 4_096;
    // At 8 fractional places even all six full 64-item slots fit the saved ratio
    // numerator bound (6 * 64 * 4096 * 1e8), before reduction and volume division.
    private static final int PREPARATION_SCALE = 8;
    private static final Map<String, Double> DEFAULT_ROOTS;
    private static final Map<String, SauceProfile> SAUCES;
    private static final Map<String, IngredientEquivalent> DEFAULT_PREPARATIONS;
    private record Settings(Map<String, Double> roots, Map<String, IngredientEquivalent> preparations) {}
    private static volatile Settings settings;

    static {
        LinkedHashMap<String, Double> r = new LinkedHashMap<>();
        r.put("chilli", 1.00); r.put("green_chilli", .50); r.put("black_pepper", .50);
        r.put("wasabi", .80); r.put("horseradish", .60); r.put("mustard_seeds", .50);
        r.put("ginger", .25); r.put("garlic", .10); r.put("onion", .05);
        r.put("sichuan_pepper_husks", .60); r.put("cinnamon_bark", .10); r.put("cloves", .20);
        DEFAULT_ROOTS = Collections.unmodifiableMap(r);
        LinkedHashMap<String, IngredientEquivalent> p = new LinkedHashMap<>();
        r.keySet().forEach(root -> p.put(MOD_ID + ":" + root, new IngredientEquivalent(root, 1)));
        String[][] halves = {{"chopped_chilli", "chilli"}, {"ground_black_pepper", "black_pepper"},
                {"grated_wasabi", "wasabi"}, {"grated_horseradish", "horseradish"},
                {"crushed_mustard", "mustard_seeds"}, {"wet_mustard", "mustard_seeds"},
                {"chopped_ginger", "ginger"}, {"chopped_garlic", "garlic"}, {"chopped_onion", "onion"},
                {"ground_sichuan_pepper", "sichuan_pepper_husks"}, {"ground_cinnamon", "cinnamon_bark"}, {"ground_cloves", "cloves"}};
        for (String[] half : halves) p.put(MOD_ID + ":" + half[0], new IngredientEquivalent(half[1], .5));
        p.put(MOD_ID + ":garlic_clove", new IngredientEquivalent("garlic", .25));
        // Fixed equivalents established from the actual pinned Ube/FD cutting and reversible recipes.
        p.put("ubesdelight:garlic", new IngredientEquivalent("garlic", 1));
        p.put("ubesdelight:garlic_chop", new IngredientEquivalent("garlic", .5));
        p.put("ubesdelight:ginger", new IngredientEquivalent("ginger", 1));
        p.put("ubesdelight:ginger_chop", new IngredientEquivalent("ginger", .5));
        p.put("farmersdelight:onion", new IngredientEquivalent("onion", 1));
        // Crates contain ingredients, but are not themselves culinary ingredient portions.
        DEFAULT_PREPARATIONS = Collections.unmodifiableMap(p);
        settings = new Settings(DEFAULT_ROOTS, DEFAULT_PREPARATIONS);
        LinkedHashMap<String, SauceProfile> s = new LinkedHashMap<>();
        sauce(s, "chilli_sauce", Map.of("chilli", 4d));
        sauce(s, "black_pepper_sauce", Map.of("black_pepper", 4d));
        sauce(s, "wasabi_sauce", Map.of("wasabi", 4d));
        sauce(s, "horseradish_sauce", Map.of("horseradish", 4d));
        sauce(s, "mustard_sauce", Map.of("mustard_seeds", 4d));
        sauce(s, "ginger_sauce", Map.of("ginger", 4d));
        sauce(s, "garlic_sauce", Map.of("garlic", 4d));
        sauce(s, "onion_sauce", Map.of("onion", 4d));
        sauce(s, "sichuan_pepper_sauce", Map.of("sichuan_pepper_husks", 4d));
        sauce(s, "cinnamon_sauce", Map.of("cinnamon_bark", 4d));
        sauce(s, "clove_sauce", Map.of("cloves", 4d));
        sauce(s, "hot_chilli_sauce", Map.of("chilli", 16d));
        sauce(s, "ginger_garlic_sauce", Map.of("ginger", 2d, "garlic", 2d));
        sauce(s, "sichuan_chilli_sauce", Map.of("sichuan_pepper_husks", 2d, "chilli", 2d));
        SAUCES = Collections.unmodifiableMap(s);
    }

    private SpiceCatalog() {}
    private static void sauce(Map<String, SauceProfile> target, String id, Map<String, Double> ingredients) {
        target.put(id, new SauceProfile(id, ingredients, BATCH_MB));
    }

    /** Accepts local paths or this mod's qualified identifiers; never other namespaces. */
    public static String localId(String id) {
        Objects.requireNonNull(id, "id");
        String result = id;
        int colon = id.indexOf(':');
        if (colon >= 0) {
            if (!MOD_ID.equals(id.substring(0, colon))) throw new IllegalArgumentException("Foreign spice identity: " + id);
            result = id.substring(colon + 1);
        }
        if (!result.matches("[a-z0-9_]+")) throw new IllegalArgumentException("Invalid spice identity: " + id);
        return result;
    }

    public static Map<String, Double> roots() { return settings.roots; }
    public static Map<String, Double> defaultRoots() { return DEFAULT_ROOTS; }
    public static double units(String id) {
        Double value = settings.roots.get(localId(id));
        if (value == null) throw new IllegalArgumentException("Unknown spice root: " + id);
        return value;
    }
    /** Includes canonical roots and explicit culinary prepared/legacy forms, keyed by qualified item ID. */
    public static Map<String, IngredientEquivalent> preparations() { return settings.preparations; }
    public static Map<String, IngredientEquivalent> defaultPreparations() { return DEFAULT_PREPARATIONS; }
    public static java.util.Optional<IngredientEquivalent> ingredient(String itemId) {
        Objects.requireNonNull(itemId, "itemId");
        String qualified = itemId.contains(":") ? itemId : MOD_ID + ":" + localId(itemId);
        return java.util.Optional.ofNullable(settings.preparations.get(qualified));
    }
    /** Validate a complete preparation overlay before a reload publishes either table. */
    public static Map<String, IngredientEquivalent> validatePreparations(Map<String, IngredientEquivalent> overrides) {
        LinkedHashMap<String, IngredientEquivalent> candidate = new LinkedHashMap<>(DEFAULT_PREPARATIONS);
        overrides.forEach((id, profile) -> {
            if (id == null || id.length() > 160 || !id.matches("[a-z0-9_.-]+:[a-z0-9_./-]+") || id.contains(".."))
                throw new IllegalArgumentException("Invalid ingredient item ID: " + id);
            Objects.requireNonNull(profile, "ingredient profile");
            if (id.startsWith(MOD_ID + ":") && DEFAULT_ROOTS.containsKey(id.substring(MOD_ID.length() + 1))
                    && !profile.equals(DEFAULT_PREPARATIONS.get(id)))
                throw new IllegalArgumentException("Canonical root identity cannot change: " + id);
            candidate.put(id, profile);
        });
        if (candidate.size() > 256) throw new IllegalArgumentException("Too many ingredient profiles");
        return Collections.unmodifiableMap(candidate);
    }
    public static synchronized void configurePreparations(Map<String, IngredientEquivalent> overrides) {
        settings = new Settings(settings.roots, validatePreparations(overrides));
    }
    public record IngredientEquivalent(String rootId, double rootEquivalents) {
        public IngredientEquivalent {
            rootId = localId(rootId);
            if (!DEFAULT_ROOTS.containsKey(rootId) || !Double.isFinite(rootEquivalents)
                    || rootEquivalents <= 0 || rootEquivalents > MAX_PREPARATION_EQUIVALENTS)
                throw new IllegalArgumentException("Invalid preparation equivalent");
            if (java.math.BigDecimal.valueOf(rootEquivalents).stripTrailingZeros().scale() > PREPARATION_SCALE)
                throw new IllegalArgumentException("Preparation precision exceeds the physical batch ratio bound");
            com.goodcontent.spicesandseasoning.sauce.SauceComposition.Fraction.decimal(rootEquivalents);
        }
        public double units() { return SpiceCatalog.units(rootId) * rootEquivalents; }
    }
    public static Map<String, SauceProfile> sauces() { return SAUCES; }
    public static SauceProfile sauce(String id) {
        SauceProfile result = SAUCES.get(localId(id));
        if (result == null) throw new IllegalArgumentException("Unknown sauce: " + id);
        return result;
    }

    /** Validates everything before publication. A failed reload cannot partially change the table. */
    public static synchronized void configure(Map<String, Double> overrides) {
        settings = new Settings(validateRoots(overrides), settings.preparations);
    }
    /** Both tables are validated first, then atomically published as one versioned snapshot. */
    public static synchronized void configureProfiles(Map<String, Double> rootOverrides,
            Map<String, IngredientEquivalent> preparationOverrides) {
        Map<String, Double> roots = validateRoots(rootOverrides);
        Map<String, IngredientEquivalent> forms = validatePreparations(preparationOverrides);
        settings = new Settings(roots, forms);
    }
    public static Map<String, Double> validateRoots(Map<String, Double> overrides) {
        LinkedHashMap<String, Double> candidate = new LinkedHashMap<>(DEFAULT_ROOTS);
        java.util.Set<String> seen = new java.util.HashSet<>();
        overrides.forEach((key, value) -> {
            String id = localId(key);
            if (!seen.add(id)) throw new IllegalArgumentException("Duplicate normalized root: " + id);
            if (!DEFAULT_ROOTS.containsKey(id)) throw new IllegalArgumentException("Unknown spice root: " + id);
            if (value == null || !Double.isFinite(value) || value < 0 || value > MAX_ROOT_POTENCY)
                throw new IllegalArgumentException("Invalid potency for " + id + ": " + value);
            com.goodcontent.spicesandseasoning.sauce.SauceComposition.Fraction.decimal(value);
            candidate.put(id, value);
        });
        return Collections.unmodifiableMap(candidate);
    }
    public static synchronized void resetDefaults() { settings = new Settings(DEFAULT_ROOTS, DEFAULT_PREPARATIONS); }

    public record SauceProfile(String id, Map<String, Double> ingredientEquivalents, int batchMb) {
        public SauceProfile {
            id = localId(id);
            if (batchMb <= 0 || batchMb > 16_000) throw new IllegalArgumentException("Invalid batch volume");
            if (ingredientEquivalents == null || ingredientEquivalents.isEmpty()) throw new IllegalArgumentException("Empty sauce");
            LinkedHashMap<String, Double> validated = new LinkedHashMap<>();
            ingredientEquivalents.forEach((key, count) -> {
                String root = localId(key);
                if (!DEFAULT_ROOTS.containsKey(root) || count == null || !Double.isFinite(count) || count <= 0 || count > 4_096)
                    throw new IllegalArgumentException("Invalid ingredient equivalent: " + key);
                if (validated.put(root, count) != null) throw new IllegalArgumentException("Duplicate root: " + root);
            });
            ingredientEquivalents = Collections.unmodifiableMap(validated);
        }
        public double unitsPerMb() {
            Map<String, Double> snapshot = settings.roots;
            double total = 0;
            for (var entry : ingredientEquivalents.entrySet()) total += snapshot.get(entry.getKey()) * entry.getValue();
            return total / batchMb;
        }
        public double unitsForMb(int amount) {
            if (amount < 0) throw new IllegalArgumentException("Negative sauce volume");
            return unitsPerMb() * amount;
        }
    }
}
