package net.mcreator.mcanomalyarchives.anomaly.sunshy;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class SunshyRulesTest {
    @Test void ordinaryWallsAreNotContainmentButCompleteDarknessIs(){
        assertEquals(64,SunshyRules.radius(false,true,false));assertEquals(21,SunshyRules.radius(false,false,false));
        assertEquals(0,SunshyRules.radius(true,true,false));assertEquals(0,SunshyRules.radius(true,false,false));
    }
    @Test void nightVisionOnlyReactivatesFiveBlockLocalField(){
        assertEquals(5,SunshyRules.radius(true,true,true));assertEquals(5,SunshyRules.radius(true,false,true));
        assertEquals(64,SunshyRules.radius(false,true,true));
    }
    @Test void progressionUsesThreeGameDaysAndPreservesOrderedStages(){
        assertEquals(24000*3,SunshyRules.INCUBATION);assertEquals(0,SunshyRules.stage(0));
        int previous=0;for(int age=0;age<=SunshyRules.INCUBATION;age+=20){int stage=SunshyRules.stage(age);assertTrue(stage>=previous&&stage<=3);previous=stage;}
        assertFalse(SunshyRules.mature(71999));assertTrue(SunshyRules.mature(72000));assertEquals(3,previous);
    }
    @Test void observableChangesPrecedeTheFinalTransformation(){
        assertEquals(1,SunshyRules.stage(24000));assertEquals(2,SunshyRules.stage(40000));assertEquals(3,SunshyRules.stage(60000));assertFalse(SunshyRules.mature(60000));
    }
}

