package net.mcreator.mcanomalyarchives.entity.ai;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class AnbulaMotionTest {
    @Test void finiteAttacksRecoverWithoutRepeating() {
        for(int action=1;action<=6;action++) {
            assertEquals(new AnbulaMotion.Pose(0,0,0,0,0,0),AnbulaMotion.sample(action,1000));
        }
    }
    @Test void fallProneRiseHaveContinuousBodyAngle() {
        assertEquals(0,AnbulaMotion.sample(10,0).prone());
        assertEquals(AnbulaMotion.sample(10,22).prone(),AnbulaMotion.sample(11,0).prone());
        assertEquals(AnbulaMotion.sample(11,1000).prone(),AnbulaMotion.sample(12,0).prone());
        assertEquals(0,AnbulaMotion.sample(12,32).prone());
        float previous=0;
        for(int i=0;i<=22;i++) { float p=AnbulaMotion.sample(10,i).prone(); assertTrue(p>=previous); previous=p; }
    }
    @Test void posesRemainFiniteAndBoundedForLateTrackingClients() {
        for(int id=0;id<20;id++) for(float time:new float[]{-20,0,3,12,32,1000000}) {
            var p=AnbulaMotion.sample(id,time);
            assertTrue(Float.isFinite(p.arm())); assertTrue(Float.isFinite(p.lean()));
            assertTrue(p.prone()>=0 && p.prone()<=1);
        }
    }
    @Test void oppositeSidestepsAndSlashesUseOppositeTwist() {
        assertEquals(-AnbulaMotion.sample(4,5).twist(),AnbulaMotion.sample(5,5).twist());
        assertTrue(AnbulaMotion.sample(1,1).twist()>0);
        assertTrue(AnbulaMotion.sample(2,1).twist()<0);
    }
}
