package net.mcreator.mcanomalyarchives.entity.ai;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class AnbulaLastStandRulesTest {
    @Test void firstHitReachingOneOrLethalTriggersButOrdinaryLowHealthDoesNot() {
        assertTrue(AnbulaLastStandRules.trigger(false,20,0,19));
        assertTrue(AnbulaLastStandRules.trigger(false,100,0,10000));
        assertFalse(AnbulaLastStandRules.trigger(false,20,0,5));
    }
    @Test void absorptionIsRespectedAndDamageLeavesExactlyOneHealth() {
        assertFalse(AnbulaLastStandRules.trigger(false,10,20,20));
        float cap=AnbulaLastStandRules.cappedDamage(10,20,100);
        assertEquals(1,10-Math.max(0,cap-20));
    }
    @Test void usedProtectionNeverTriggersAgainRegardlessOfHealth() {
        assertFalse(AnbulaLastStandRules.trigger(true,20,0,100));
        assertFalse(AnbulaLastStandRules.trigger(true,100,0,10000));
    }
    @Test void recoveryIsTwentyPercentNotFullHealth() {
        assertEquals(20,AnbulaLastStandRules.recoveryHealth(100));
        assertEquals(40,AnbulaLastStandRules.recoveryHealth(200));
    }
    @Test void twentyPercentRemainsDownAndLaterLethalHitIsUnprotected() {
        float downed=AnbulaLastStandRules.recoveryHealth(100);
        assertFalse(AnbulaCombatRules.finishRecovery(0,downed,100));
        assertFalse(AnbulaCombatRules.finishRecovery(1200,downed,100));
        assertFalse(AnbulaLastStandRules.trigger(true,downed,0,100));
    }
    @Test void slowRecoveryAndPlayerRescueBothPermitGettingUp() {
        assertFalse(AnbulaCombatRules.finishRecovery(1199,32,100));
        assertTrue(AnbulaCombatRules.finishRecovery(1200,32,100));
        assertTrue(AnbulaCombatRules.finishRecovery(30,100,100));
        assertFalse(AnbulaCombatRules.finishRecovery(1201,24,100));
    }

}
