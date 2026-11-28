package net.mcreator.mcanomalyarchives.entity.ai;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class AnbulaEquipmentRulesTest {
    @Test void shieldOnlyComesOutForAwakeNonGunCombat() {
        assertFalse(AnbulaEquipmentRules.showShield(false,false,false));
        assertFalse(AnbulaEquipmentRules.showShield(true,false,true));
        assertFalse(AnbulaEquipmentRules.showShield(true,true,false));
        assertTrue(AnbulaEquipmentRules.showShield(true,false,false));
    }
    @Test void collapseAndRecoveryDoNotApplyVanillaCenterBasedHeightShift() {
        assertTrue(AnbulaEquipmentRules.preserveFeet(true,1.8f));
        assertTrue(AnbulaEquipmentRules.preserveFeet(false,.6f));
        assertFalse(AnbulaEquipmentRules.preserveFeet(false,1.8f));
        // Old transition raises an entity by 0.6 blocks even on flat ground.
        assertEquals(.6,(1.8-.6)/2,.00001);
    }
}
