package net.mcreator.mcanomalyarchives.anomaly.sunshy;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SunshyBodyShapeTest {
    @Test void lengtheningLegsKeepsStandingFeetOnTheGround(){
        for(int stage=0;stage<=3;stage++){
            var s=SunshyBodyShape.at(stage);
            double shoulderHeight=1.5+s.footLift();
            double hipHeight=shoulderHeight-.75*s.torsoLength();
            assertEquals(0,hipHeight-.75*s.legLength(),1e-6);
            assertTrue(s.legLength()>=s.torsoLength());
        }
    }
    @Test void stagesAreBoundedAndHealthyBodyIsUnchanged(){
        assertEquals(new SunshyBodyShape(1,1,1,1,1),SunshyBodyShape.at(0));
        assertEquals(SunshyBodyShape.at(0),SunshyBodyShape.at(-1));
        assertEquals(SunshyBodyShape.at(3),SunshyBodyShape.at(99));
    }
}
