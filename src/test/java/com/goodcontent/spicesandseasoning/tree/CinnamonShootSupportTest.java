package com.goodcontent.spicesandseasoning.tree;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import static com.goodcontent.spicesandseasoning.tree.CinnamonStoolSupport.*;
import static org.junit.jupiter.api.Assertions.*;

class CinnamonShootSupportTest {
    @Test void unloadedNeighborIsNotReadOrMistakenForAbsentSupport() {
        var shoot = new BlockPos(15, 64, 3);
        var east = shoot.east();
        assertEquals(UNKNOWN, scan(shoot, p -> !p.equals(east), p -> {
            assertNotEquals(east, p);
            return false;
        }));
        assertEquals(ABSENT, scan(shoot, p -> true, p -> false));
        assertEquals(LIVE, scan(shoot, p -> true, east::equals));
        assertEquals(LIVE, scan(shoot, p -> !p.equals(east), shoot.west()::equals));
    }
}
