package com.goodcontent.spicesandseasoning.cultivation;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WildSpiceShelterTest {
    @Test void shelteredCandidatesCanPassSeparateGingerAndWasabiLightRules() {
        int open = WildSpiceShelter.estimate(0,false);
        int fringe = WildSpiceShelter.estimate(1,false);
        int underCanopy = WildSpiceShelter.estimate(2,false);
        assertFalse(PlantKind.GINGER.physical(.75f,open,true,false,true));
        assertTrue(PlantKind.GINGER.physical(.75f,fringe,true,false,true));
        assertFalse(PlantKind.WASABI.physical(.75f,fringe,true,false,true));
        assertTrue(PlantKind.WASABI.physical(.75f,underCanopy,true,false,true));
        assertFalse(PlantKind.WASABI.physical(.75f,underCanopy,false,false,true));
        assertFalse(PlantKind.MUSTARD.physical(.75f,WildSpiceShelter.estimate(0,true),true,false,true));
    }
}
