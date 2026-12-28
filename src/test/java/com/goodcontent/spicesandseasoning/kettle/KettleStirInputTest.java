package com.goodcontent.spicesandseasoning.kettle;

import org.junit.jupiter.api.Test;

import static com.goodcontent.spicesandseasoning.kettle.KettleStirInput.*;
import static org.junit.jupiter.api.Assertions.*;

class KettleStirInputTest {
    @Test void dragExitRequiresFreshPressEvenAfterReenter() {
        var input = new KettleStirInput();
        assertEquals(0, input.begin(true, FREE));
        assertEquals(2, input.tick(false, true, OWNED));
        assertEquals(-1, input.tick(true, true, FREE));
        assertEquals(0, input.begin(true, FREE));
    }

    @Test void onlyReadyAndUncontestedGesturesPulse() {
        var input = new KettleStirInput();
        assertEquals(-1, input.begin(false, FREE));
        assertEquals(-1, input.begin(true, BUSY));
        assertEquals(0, input.begin(true, FREE));
        assertEquals(1, input.tick(true, true, OWNED));
        assertEquals(2, input.tick(true, false, OWNED));
        assertFalse(input.active());
        assertEquals(-1, input.tick(true, true, FREE));
    }

    @Test void rejectedOrLostOwnershipCannotHeartbeatIndefinitely() {
        var input = new KettleStirInput();
        assertEquals(0, input.begin(true, FREE));
        for (int tick = 0; tick < 20; tick++) assertEquals(1, input.tick(true, true, FREE));
        assertEquals(2, input.tick(true, true, FREE));
        assertEquals(0, input.begin(true, FREE));
        assertEquals(1, input.tick(true, true, OWNED));
        assertEquals(2, input.tick(true, true, BUSY));
    }
}
