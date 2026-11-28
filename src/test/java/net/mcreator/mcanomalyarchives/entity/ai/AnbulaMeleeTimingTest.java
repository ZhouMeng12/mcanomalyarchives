package net.mcreator.mcanomalyarchives.entity.ai;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class AnbulaMeleeTimingTest {
    @Test void comboHitsClearVanillaDamageImmunityButStayFast() {
        int first=AnbulaMeleeTiming.impact(1);
        int second=AnbulaMeleeTiming.duration(1)+AnbulaMeleeTiming.impact(2);
        int third=AnbulaMeleeTiming.duration(1)+AnbulaMeleeTiming.duration(2)+AnbulaMeleeTiming.impact(3);
        assertTrue(second-first>=10); assertTrue(third-second>=10);
        assertTrue(third-first<=25);
        assertTrue(AnbulaMeleeTiming.duration(3)+2<26+6);
    }
    @Test void dodgeCanInterruptWindupAndRecoveryButNotImpact() {
        for(int stage=1;stage<=3;stage++) {
            int hit=AnbulaMeleeTiming.impact(stage);
            assertTrue(AnbulaMeleeTiming.interruptible(stage,0));
            assertFalse(AnbulaMeleeTiming.interruptible(stage,hit-1));
            assertFalse(AnbulaMeleeTiming.interruptible(stage,hit));
            assertTrue(AnbulaMeleeTiming.interruptible(stage,hit+1));
        }
    }
    @Test void clientSwingReachesImpactAndReturnsToNeutralAtServerEnd() {
        for(int stage=1;stage<=3;stage++) {
            var impact=AnbulaMotion.sample(stage,AnbulaMeleeTiming.impact(stage));
            var wind=AnbulaMotion.sample(stage,AnbulaMeleeTiming.impact(stage)-2);
            assertTrue(impact.arm()>wind.arm());
            assertEquals(new AnbulaMotion.Pose(0,0,0,0,0,0),AnbulaMotion.sample(stage,AnbulaMeleeTiming.duration(stage)));
        }
    }
}
