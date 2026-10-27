package com.bettercontent.betterspicyfarmers;

import com.bettercontent.betterspicyfarmers.api.SpiceCatalog;
import com.bettercontent.betterspicyfarmers.core.SpiceMath;
import java.util.LinkedHashMap;
import java.util.Map;

/** Dependency-free execution of the actual production catalogue/math; not a Minecraft acceptance test. */
public final class CoreContractMain {
    private static int assertions;
    private static void check(boolean value) { assertions++; if (!value) throw new AssertionError("assertion " + assertions); }
    private static void near(double expected, double actual) { check(Math.abs(expected - actual) < 1e-10); }
    private static void bad(Runnable action) {
        assertions++;
        try { action.run(); } catch (IllegalArgumentException | NullPointerException expected) { return; }
        throw new AssertionError("Expected validation failure " + assertions);
    }
    public static void main(String[] args) {
        check(SpiceCatalog.roots().size() == 12);
        check(SpiceCatalog.sauces().size() == 14);
        check(SpiceCatalog.preparations().size() == 30);
        near(.05, SpiceCatalog.ingredient("chopped_garlic").orElseThrow().units());
        near(.025, SpiceCatalog.ingredient("garlic_clove").orElseThrow().units());
        near(.125, SpiceCatalog.ingredient("ubesdelight:ginger_chop").orElseThrow().units());
        check(SpiceCatalog.ingredient("minecraft:garlic").isEmpty());
        check(SpiceCatalog.ingredient("chilli_seeds").isEmpty());
        check(SpiceCatalog.ingredient("wasabi_leaves").isEmpty());
        check(SpiceCatalog.ingredient("ubesdelight:garlic_crate").isEmpty());
        for (var entry : SpiceCatalog.defaultPreparations().entrySet()) {
            var form = entry.getValue();
            near(SpiceCatalog.units(form.rootId()) * form.rootEquivalents(), form.units());
        }
        var oldRoots = SpiceCatalog.roots();
        var oldForms = SpiceCatalog.preparations();
        bad(() -> SpiceCatalog.configureProfiles(Map.of("chilli", 2d), Map.of("invalid", new SpiceCatalog.IngredientEquivalent("chilli", .5))));
        check(oldRoots == SpiceCatalog.roots());
        check(oldForms == SpiceCatalog.preparations());
        bad(() -> SpiceCatalog.configureProfiles(Map.of("chilli", 2d), Map.of("better_spicy_farmers:chilli", new SpiceCatalog.IngredientEquivalent("garlic", 1))));
        check(oldRoots == SpiceCatalog.roots());
        check(oldForms == SpiceCatalog.preparations());
        SpiceCatalog.configureProfiles(Map.of("garlic", .2), Map.of("better_spicy_farmers:chopped_garlic", new SpiceCatalog.IngredientEquivalent("garlic", .25)));
        near(.05, SpiceCatalog.ingredient("chopped_garlic").orElseThrow().units());
        near(.05, SpiceCatalog.ingredient("garlic_clove").orElseThrow().units());
        SpiceCatalog.resetDefaults();
        near(1, SpiceCatalog.units("better_spicy_farmers:chilli"));
        near(.5, SpiceCatalog.units("green_chilli"));
        near(.05, SpiceCatalog.units("onion"));
        for (var sauce : SpiceCatalog.sauces().values()) {
            double total = sauce.ingredientEquivalents().entrySet().stream()
                    .mapToDouble(e -> SpiceCatalog.units(e.getKey()) * e.getValue()).sum();
            near(total, sauce.unitsForMb(1000));
            near(total, 4 * sauce.unitsForMb(250));
            near(sauce.unitsForMb(250), 5 * sauce.unitsForMb(50));
            near(total, sauce.unitsForMb(333) + sauce.unitsForMb(667));
            near(0, sauce.unitsForMb(0));
            bad(() -> sauce.unitsForMb(-1));
        }
        near(.2, SpiceCatalog.sauce("chilli_sauce").unitsForMb(50));
        near(.8, SpiceCatalog.sauce("hot_chilli_sauce").unitsForMb(50));
        near(.035, SpiceCatalog.sauce("ginger_garlic_sauce").unitsForMb(50));
        bad(() -> SpiceCatalog.units("minecraft:chilli"));
        bad(() -> SpiceCatalog.units("no_such_root"));
        bad(() -> SpiceCatalog.sauce("no_such_sauce"));
        bad(() -> SpiceCatalog.localId("../../onion"));
        bad(() -> new SpiceCatalog.SauceProfile("empty", Map.of(), 1000));
        bad(() -> new SpiceCatalog.SauceProfile("bad", Map.of("chilli", 0d), 1000));
        bad(() -> new SpiceCatalog.SauceProfile("bad", Map.of("missing", 1d), 1000));
        bad(() -> new SpiceCatalog.SauceProfile("bad", Map.of("chilli", 1d), 0));
        for (double value : new double[]{-1, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY, 1001}) {
            Map<String, Double> before = SpiceCatalog.roots();
            bad(() -> SpiceCatalog.configure(Map.of("chilli", value)));
            check(before == SpiceCatalog.roots());
        }
        Map<String, Double> overrides = new LinkedHashMap<>();
        overrides.put("chilli", 2d);
        SpiceCatalog.configure(overrides);
        overrides.put("chilli", 100d);
        near(2, SpiceCatalog.units("chilli"));
        near(.4, SpiceCatalog.sauce("chilli_sauce").unitsForMb(50));
        SpiceCatalog.resetDefaults();
        near(1, SpiceCatalog.units("chilli"));
        near(.2, SpiceCatalog.sauce("chilli_sauce").unitsForMb(50));
        for (int i = 0; i <= 1000; i++) {
            double dose = i / 100d;
            near(Math.min(8, 4 * dose), SpiceMath.hpCost(dose));
            near(Math.min(1, .2 * dose), SpiceMath.dietGain(dose));
            for (double amp : new double[]{0, .5, 1, 2, 4}) {
                double level = i / 1000d;
                near(.4 * Math.min(1, level * amp), SpiceMath.miningBonus(level, amp));
                near(.2 * Math.min(1, level * amp), SpiceMath.movementBonus(level, amp));
                check(SpiceMath.miningBonus(level, amp) <= .4);
                check(SpiceMath.movementBonus(level, amp) <= .2);
            }
        }
        near(4, SpiceMath.hpCost(2, 3, 4));
        near(.15, SpiceMath.movementBonus(.5, 1, .3));
        near(.3, SpiceMath.miningBonus(.5, 1, .6));
        near(8, SpiceMath.hpCost(Double.MAX_VALUE));
        check(!SpiceMath.canEat(20, 20, 0));
        check(SpiceMath.canEat(20, 19, 0));
        check(SpiceMath.canEat(19, 19, 0));
        check(SpiceMath.canEat(20, 20, .001));
        for (double invalid : new double[]{-1, Double.NaN, Double.POSITIVE_INFINITY}) {
            bad(() -> SpiceMath.hpCost(invalid));
            bad(() -> SpiceMath.dietGain(invalid));
            bad(() -> SpiceMath.miningBonus(invalid, 1));
            bad(() -> SpiceMath.movementBonus(1, invalid));
            bad(() -> SpiceMath.canEat(10, 5, invalid));
        }
        bad(() -> SpiceMath.canEat(21, 5, 0));
        bad(() -> SpiceMath.canEat(20, Float.NaN, 0));
        System.out.println("SPICY_CORE_CONTRACT assertions=" + assertions + " PASS (production catalogue/math only)");
    }
}
