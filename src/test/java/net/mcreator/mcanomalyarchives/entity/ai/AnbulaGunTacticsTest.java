package net.mcreator.mcanomalyarchives.entity.ai;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class AnbulaGunTacticsTest {
    @Test void heavyThreatsForceRangeEvenWithShortRangeGun() {
        var r=AnbulaGunTactics.range("shotgun",true);
        assertTrue(r.near()>=18);
        assertTrue(AnbulaGunTactics.retreat(16,r,false));
        assertFalse(AnbulaGunTactics.retreat(23,r,false));
    }
    @Test void reloadingStartsRetreatEarlier() {
        var r=AnbulaGunTactics.range("rifle",false);
        assertFalse(AnbulaGunTactics.retreat(10,r,false));
        assertTrue(AnbulaGunTactics.retreat(10,r,true));
    }
    @Test void automaticFireHasNoArtificialThreeRoundPause() {
        for(int bullet=0;bullet<30;bullet++) assertEquals(1,AnbulaGunTactics.shotDelay("AUTO"));
        assertTrue(AnbulaGunTactics.shotDelay("SEMI")>AnbulaGunTactics.shotDelay("AUTO"));
    }
    @Test void aimInsideTargetRatherThanPastEyeHeight() {
        for(double height:new double[]{.5,1.8,2.9}) {
            assertTrue(AnbulaGunTactics.aimHeight(height)>height*.5);
            assertTrue(AnbulaGunTactics.aimHeight(height)<height);
        }
    }
}
