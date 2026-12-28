package com.goodcontent.spicesandseasoning.natural;

import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class NaturalLedgerFailureTest {
    @Test void nullEmptyAndBlankReasonsAreStickyFailures() {
        for (String missing : new String[] {null, "", "  "}) {
            var ledger = new ObserverLedger();
            ledger.invalidate(missing);
            ledger.invalidate("LATER_FAILURE");
            assertFalse(ledger.valid());
            assertEquals(-1, ledger.emit("request", new JsonObject()));
            assertEquals("UNSPECIFIED_OBSERVER_FAILURE", ledger.snapshot().get("invalid").getAsString());
        }
    }

    @Test void anExhaustedOrSealedQueueCannotRecordAnAdmission() {
        var full = new ObserverLedger();
        for (int i = 0; i < ObserverLedger.QUEUE_EVENTS; i++) assertEquals(i+1, full.emit("status", new JsonObject()));
        assertEquals(-1, full.emit("request", new JsonObject()));
        assertEquals(ObserverLedger.QUEUE_EVENTS, full.snapshot().get("events").getAsInt());
        assertEquals("QUEUE_OVERFLOW", full.snapshot().get("invalid").getAsString());
        var sealed = new ObserverLedger();
        sealed.seal();
        assertEquals(-1, sealed.emit("request", new JsonObject()));
        assertEquals(0, sealed.snapshot().get("events").getAsInt());
    }
}
