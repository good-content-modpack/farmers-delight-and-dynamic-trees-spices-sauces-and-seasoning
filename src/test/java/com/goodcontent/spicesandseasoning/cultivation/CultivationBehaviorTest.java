package com.goodcontent.spicesandseasoning.cultivation;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

final class CultivationBehaviorTest {
    @Test void actualProductionProfilesAndHarvestTransitions() { CultivationBehavior.main(new String[0]); }

    @Test void refusedAgeChangeOrUprootCannotEmitAnyYield() {
        for (PlantKind kind : List.of(PlantKind.SICHUAN_PEPPER, PlantKind.WASABI)) {
            var plan = HarvestPlan.choose(kind, 7, false, true, true);
            var events = new ArrayList<String>();
            assertFalse(plan.commit(() -> { events.add("refused"); return false; }, y -> events.add(y.item())));
            assertEquals(List.of("refused"), events);
            events.clear();
            assertTrue(plan.commit(() -> { events.add("committed"); return true; }, y -> events.add(y.item())));
            assertEquals("committed", events.get(0));
            assertEquals(plan.yields().stream().map(HarvestPlan.Yield::item).toList(), events.subList(1, events.size()));
        }
    }
}
