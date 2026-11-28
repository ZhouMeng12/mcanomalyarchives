package net.mcreator.mcanomalyarchives.dialogue;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class DialogueMotionTest {
    private void neutral(DialogueMotion.Pose p){
        assertEquals(0,p.headPitch(),.0001);assertEquals(0,p.headYaw(),.0001);assertEquals(0,p.headRoll(),.0001);
        assertEquals(0,p.bodyRoll(),.0001);assertEquals(0,p.rightPitch(),.0001);assertEquals(0,p.rightRoll(),.0001);
        assertEquals(0,p.leftPitch(),.0001);assertEquals(0,p.leftRoll(),.0001);
    }
    @Test void gesturesStartNeutralAndNeverLoopWhileWaiting(){
        for(int id=1;id<=10;id++){neutral(DialogueMotion.sample(id,0));neutral(DialogueMotion.sample(id,64));neutral(DialogueMotion.sample(id,1200));}
    }
    @Test void thoughtsWarningAndExplanationHaveDifferentSilhouettes(){
        assertNotEquals(DialogueMotion.sample(7,12),DialogueMotion.sample(9,12));
        assertTrue(DialogueMotion.sample(8,12).headPitch()<0);
        assertTrue(DialogueMotion.sample(6,12).headPitch()>0);
        assertTrue(DialogueMotion.sample(10,12).leftRoll()<0);
    }
    @Test void legacySampleGetsSelectiveActingWithoutGuessingEditedText(){
        assertEquals(8,DialogueMotion.svanLine("它和普通的云长得一样，不过它专挑低处出现。"));
        assertEquals(1,DialogueMotion.svanLine("请保持原样，不需要手势。"));
    }
    @Test void idleAndUnknownPosesDoNotRaiseArms(){
        for(float t:new float[]{-1,0,12,40,200}){neutral(DialogueMotion.sample(1,t));neutral(DialogueMotion.sample(999,t));}
    }
}
