package net.mcreator.mcanomalyarchives.entity.ai;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class AnbulaGunProgressTest {
    @Test void frozenOperationRecoversOncePerTimeoutNotEveryTick() {
        var p=new AnbulaGunProgress();
        assertFalse(p.stalled("NO_AMMO",0,0));
        assertFalse(p.stalled("NO_AMMO",0,99));
        assertTrue(p.stalled("NO_AMMO",0,100));
        assertFalse(p.stalled("NO_AMMO",0,101));
    }
    @Test void longReloadWithChangingCountdownIsNeverReset() {
        var p=new AnbulaGunProgress();
        for(int tick=0;tick<2400;tick++) assertFalse(p.stalled("RELOADING",2400-tick,tick));
    }
    @Test void advancingStateAndSuccessfulShotsResetWatchdog() {
        var p=new AnbulaGunProgress();
        p.stalled("NO_AMMO",0,0);
        assertFalse(p.stalled("RELOADING",100,99));
        p.clear(198);
        assertFalse(p.stalled("NO_AMMO",0,199));
    }
    @Test void slowCustomBoltRespectsItsNativeDuration() {
        var p=new AnbulaGunProgress();
        assertFalse(p.stalled("IS_BOLTING",0,0,640));
        assertFalse(p.stalled("IS_BOLTING",0,600,640));
        assertTrue(p.stalled("IS_BOLTING",0,640,640));
    }
}
