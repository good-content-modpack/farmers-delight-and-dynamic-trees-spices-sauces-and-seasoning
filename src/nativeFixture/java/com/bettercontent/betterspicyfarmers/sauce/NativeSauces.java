package com.bettercontent.betterspicyfarmers.sauce;

import com.bettercontent.betterspicyfarmers.api.SpiceCatalog;
import com.bettercontent.betterspicyfarmers.kettle.KettleBatch;
import com.bettercontent.betterspicyfarmers.seasoning.SeasoningDose;
import java.util.ArrayList;
import java.util.List;

/** Fixture-only captured reference recipes; never register a legacy sauce or fluid. */
public final class NativeSauces {
    private NativeSauces() {}
    public static SauceComposition named(String id) {
        var profile = SpiceCatalog.sauce(id);
        List<KettleBatch.SlotInput> slots = new ArrayList<>();
        for (var entry : profile.ingredientEquivalents().entrySet()) {
            int count = Math.toIntExact(Math.round(entry.getValue()));
            if (count != entry.getValue()) throw new IllegalArgumentException("Fixture recipe needs whole root counts");
            slots.add(new KettleBatch.SlotInput(entry.getKey(), 1, count));
        }
        while (slots.size() < 6) slots.add(new KettleBatch.SlotInput("!empty", 1, 0));
        return SauceComposition.of(slots, slots.stream().map(KettleBatch.SlotInput::count).toList(), SpiceCatalog.roots());
    }
    public static SeasoningDose dose(String name, int mb) {
        if (mb < 0 || mb > 250 || mb % 50 != 0) throw new IllegalArgumentException("Invalid fixture dose");
        SeasoningDose value = SeasoningDose.EMPTY;
        for (int i = 0; i < mb; i += 50) value = value.add(named(name), 50);
        return value;
    }
}
