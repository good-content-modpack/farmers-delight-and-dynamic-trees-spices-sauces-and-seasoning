package com.goodcontent.spicesandseasoning.data;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ResourceActivationTest {
    @Test void preparedOrFailedReloadCannotPublishUntilThatResourceManagerIsActive() {
        var stage = new ResourceActivation<Object,String>();
        var previous = new Object();
        var failed = new Object();
        var later = new Object();
        stage.stage(previous,"old");
        assertEquals("old",stage.consume(previous));
        stage.stage(failed,"never");
        assertNull(stage.consume(previous));
        stage.stage(later,"new");
        assertEquals("new",stage.consume(later));
        assertNull(stage.consume(later));
        stage.clear();
        assertNull(stage.consume(failed));
    }

    @Test void staleLocalPacketCannotWriteServerAuthority() {
        assertFalse(ResourceActivation.mayPublishRemote(true,true));
        assertFalse(ResourceActivation.mayPublishRemote(false,false));
        assertTrue(ResourceActivation.mayPublishRemote(false,true));
    }
}
