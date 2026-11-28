package net.mcreator.mcanomalyarchives.entity.ai;
import java.util.EnumSet;
import net.minecraft.world.entity.ai.goal.Goal;
import net.mcreator.mcanomalyarchives.entity.AnbulaEntity;
import net.mcreator.mcanomalyarchives.compat.TaczCompat;
/** Guns take precedence at every range, including empty magazines: their own goal handles reload/retreat. */
public class SwitchWeaponGoal extends Goal {
    private final AnbulaEntity anbula;
    private int nextSwitch, desired=-1;
    public SwitchWeaponGoal(AnbulaEntity mob) { anbula=mob; setFlags(EnumSet.noneOf(Flag.class)); }
    @Override public boolean canUse() {
        if(!anbula.isCombatActive() || anbula.getTarget()==null) return false;
        int gun=anbula.findGunSlot();
        if(gun>=0) { desired=gun; return desired!=anbula.getActiveWeaponSlot(); }
        if(anbula.tickCount<nextSwitch || anbula.isRecoveringMove()) return false;
        desired=anbula.distanceToSqr(anbula.getTarget())>36?anbula.findRangedSlot():anbula.findBestMeleeSlot();
        if(desired<0) desired=anbula.findBestMeleeSlot();
        return desired>=0 && desired!=anbula.getActiveWeaponSlot();
    }
    @Override public boolean canContinueToUse() { return false; }
    @Override public void start() {
        nextSwitch=anbula.tickCount+20;
        TaczCompat.stop(anbula);
        anbula.setActiveWeaponSlot(desired);
    }
}
