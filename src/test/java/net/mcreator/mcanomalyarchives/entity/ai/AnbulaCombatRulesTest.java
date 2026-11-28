package net.mcreator.mcanomalyarchives.entity.ai;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class AnbulaCombatRulesTest {
    @Test void oneSmallHitDoesNotTriggerRageButRepeatedHitsDo() {
        assertFalse(AnbulaCombatRules.rage(0,1,3,100,false));
        assertTrue(AnbulaCombatRules.rage(0,2,3,100,false));
        assertTrue(AnbulaCombatRules.rage(0,1,15,100,false));
        assertFalse(AnbulaCombatRules.rage(20,3,30,100,true));
    }
    @Test void ownerEventsCannotReplayOrComeFromFuture() {
        assertTrue(AnbulaCombatRules.recentEvent(100,90,89));
        assertFalse(AnbulaCombatRules.recentEvent(100,90,90));
        assertFalse(AnbulaCombatRules.recentEvent(201,90,89));
        assertFalse(AnbulaCombatRules.recentEvent(100,110,89));
    }
    @Test void timeoutDoesNotWakeBelowFaintThreshold() {
        assertFalse(AnbulaCombatRules.finishRecovery(1200,19,100));
        assertTrue(AnbulaCombatRules.finishRecovery(1200,25,100));
        assertTrue(AnbulaCombatRules.finishRecovery(100,100,100));
    }
}
