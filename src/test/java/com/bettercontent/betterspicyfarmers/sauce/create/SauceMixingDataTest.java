package com.bettercontent.betterspicyfarmers.sauce.create;

import com.bettercontent.betterspicyfarmers.api.SpiceCatalog;
import com.bettercontent.betterspicyfarmers.kettle.KettleBatch;
import com.bettercontent.betterspicyfarmers.sauce.SauceComposition;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Real shared production composition arithmetic; native block/kinetic evidence is separate. */
public final class SauceMixingDataTest {
    @Test void bothMakersCaptureIdenticalRootUnitsAndYield() {
        for (var profile : SpiceCatalog.sauces().values()) {
            var slots = new ArrayList<KettleBatch.SlotInput>();
            // Six selections; count per selection may exceed one (hot chilli requires sixteen).
            for (var e : profile.ingredientEquivalents().entrySet())
                slots.add(new KettleBatch.SlotInput(e.getKey(), 1, Math.toIntExact(Math.round(e.getValue()))));
            while (slots.size() < 6) slots.add(new KettleBatch.SlotInput("!empty", 1, 0));
            var counts = slots.stream().map(KettleBatch.SlotInput::count).toList();
            var manual = SauceComposition.of(slots, counts, SpiceCatalog.roots());
            var automatic = SauceComposition.of(List.copyOf(slots), List.copyOf(counts), SpiceCatalog.roots());
            assertEquals(manual, automatic, profile.id());
            assertEquals(profile.unitsForMb(1000), 4 * manual.unitsPerMb() * 250, 1e-10, profile.id());
            assertEquals(profile.unitsForMb(1000), 20 * manual.unitsPerMb() * 50, 1e-10, profile.id());
            assertEquals(manual, SauceComposition.read(manual.save()).orElseThrow());
        }
    }
}
