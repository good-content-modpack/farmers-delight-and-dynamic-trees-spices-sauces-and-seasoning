package com.bettercontent.betterspicyfarmers.sauce;

import com.bettercontent.betterspicyfarmers.api.SpiceCatalog;
import com.bettercontent.betterspicyfarmers.kettle.KettleBatch;
import java.util.List;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Pure codecs/equivalence; physical ItemStacks and world transactions require native tests. */
public class BottleBatchContractTest {
    private static SauceComposition composition() {
        return SauceComposition.of(List.of(new KettleBatch.SlotInput("chilli", 1, 2),
                new KettleBatch.SlotInput("garlic", .5, 2), new KettleBatch.SlotInput("!empty", 1, 0),
                new KettleBatch.SlotInput("!empty", 1, 0), new KettleBatch.SlotInput("!empty", 1, 0),
                new KettleBatch.SlotInput("!empty", 1, 0)), List.of(2, 2, 0, 0, 0, 0), SpiceCatalog.roots());
    }
    @Test void canonicalAndCaptured() {
        var left = composition();
        var reversed = SauceComposition.of(List.of(new KettleBatch.SlotInput("garlic", .5, 2),
                new KettleBatch.SlotInput("chilli", 1, 2), new KettleBatch.SlotInput("!empty", 1, 0),
                new KettleBatch.SlotInput("!empty", 1, 0), new KettleBatch.SlotInput("!empty", 1, 0),
                new KettleBatch.SlotInput("!empty", 1, 0)), List.of(2, 2, 0, 0, 0, 0), SpiceCatalog.roots());
        assertEquals(left, reversed);
        assertEquals(left.identity(), reversed.identity());
        var captured = left.unitsPerMb();
        SpiceCatalog.configure(Map.of("chilli", 42d));
        try { assertEquals(captured, left.unitsPerMb()); assertNotEquals(left, composition()); }
        finally { SpiceCatalog.resetDefaults(); }
        assertEquals(left, SauceComposition.read(left.save()).orElseThrow());
    }
    @Test void malformedPayloadNeverRefills() {
        var value = new SauceBottleData.Contents(composition(), 5);
        var tag = SauceBottleData.encode(value);
        assertEquals(value, SauceBottleData.decode(tag).orElseThrow());
        for (int amount : new int[]{0, -1, 6, Integer.MAX_VALUE}) {
            CompoundTag broken = tag.copy(); broken.putInt("remaining_doses", amount);
            assertTrue(SauceBottleData.decode(broken).isEmpty());
        }
        CompoundTag broken = tag.copy(); broken.putInt("v", 2);
        assertTrue(SauceBottleData.decode(broken).isEmpty());
        broken = tag.copy(); broken.putString("extra", "sauce");
        assertTrue(SauceBottleData.decode(broken).isEmpty());
        broken = tag.copy(); broken.remove("composition");
        assertTrue(SauceBottleData.decode(broken).isEmpty());
        broken = tag.copy(); broken.getCompound("composition").getList("roots", 10).getCompound(0).putLong("d", 0);
        assertTrue(SauceBottleData.decode(broken).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> new SauceBottleData.Contents(composition(), 0));
    }
}
