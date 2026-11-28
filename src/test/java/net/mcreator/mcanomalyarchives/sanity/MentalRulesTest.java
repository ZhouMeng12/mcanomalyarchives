package net.mcreator.mcanomalyarchives.sanity;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class MentalRulesTest {
    @Test void dangerousIntervalsNeverBankRestForAnInstantReward(){
        var step=MentalRules.advanceRecovery(580,false,600);
        assertEquals(0,step.ticks());assertFalse(step.gained());
        assertFalse(MentalRules.advanceRecovery(step.ticks(),true,600).gained());
    }
    @Test void stackingEveryComfortRemainsSlowerThanOldFullHealthRecovery(){
        int interval=MentalRules.interval(true,true,true,true),ticks=0,gained=0;
        for(int second=0;second<60;second++){
            var step=MentalRules.advanceRecovery(ticks,true,interval);ticks=step.ticks();if(step.gained())gained++;
        }
        assertTrue(gained<=7);assertTrue(gained>=2);
    }
    @Test void settlingUsesWorldTicksAndRequiresTheFullDelay(){
        for(long now=1000;now<1300;now++)assertFalse(MentalRules.settled(now,1300));
        assertTrue(MentalRules.settled(1300,1300));
    }
    @Test void sadnessSubsidesBeforeNeutralMoodReplacesIt(){
        var mood=new MentalRules.Mood(2,99);
        for(int second=0;second<10;second++)mood=MentalRules.transition(mood.kind(),mood.strength(),0,35);
        assertEquals(2,mood.kind());assertEquals(79,mood.strength());
        for(int second=0;second<40;second++)mood=MentalRules.transition(mood.kind(),mood.strength(),0,35);
        assertEquals(new MentalRules.Mood(0,35),mood);
    }
    @Test void strongNewFearOverridesHappinessWithoutAnInstantFullScaleJump(){
        assertEquals(new MentalRules.Mood(4,65),MentalRules.transition(1,60,4,85));
    }
    @Test void corruptMoodInputsRemainBounded(){
        var mood=MentalRules.transition(-10,999,999,-3);
        assertTrue(mood.kind()>=0&&mood.kind()<MentalRules.EMOTIONS.length);
        assertTrue(mood.strength()>=0&&mood.strength()<=100);
    }
}
