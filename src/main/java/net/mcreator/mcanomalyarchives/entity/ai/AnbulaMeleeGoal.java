package net.mcreator.mcanomalyarchives.entity.ai;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.InteractionHand;
import net.mcreator.mcanomalyarchives.entity.AnbulaEntity;
import net.mcreator.mcanomalyarchives.compat.TaczCompat;
/** Timed attacks: wind-up, one hit, recovery; chains only after a successful hit. */
public class AnbulaMeleeGoal extends MeleeAttackGoal {
    private final AnbulaEntity anbula;
    private int stage, elapsed, pause;
    private boolean landed;
    public AnbulaMeleeGoal(AnbulaEntity mob,double speed,boolean follow) { super(mob,speed,follow); anbula=mob; }
    @Override public boolean canUse() {
        if (anbula.isRecoveringMove()) return false; return anbula.isCombatActive() && !anbula.hasGun() && super.canUse(); }
    @Override public boolean canContinueToUse() { return anbula.isCombatActive() && !anbula.hasGun() && super.canContinueToUse(); }
    @Override public boolean isInterruptable() { return AnbulaMeleeTiming.interruptible(stage,elapsed); }
    @Override public void tick() {
        if(anbula.isRecoveringMove()) { stage=0; return; }
        LivingEntity t=anbula.getTarget();
        if(t==null || !anbula.canAttack(t)) return;
        anbula.getLookControl().setLookAt(t,30,30);
        if(pause>0) { pause--; reposition(t,false); return; }
        if(stage==0) {
            if(anbula.distanceToSqr(t)>5 || !anbula.getSensing().hasLineOfSight(t)) { anbula.getNavigation().moveTo(t,1.45); return; }
            begin(anbula.consumeCounter()?2:1);
        }
        elapsed++;
        int hit=AnbulaMeleeTiming.impact(stage);
        int duration=AnbulaMeleeTiming.duration(stage);
        if(elapsed<hit) reposition(t,true);
        else if(elapsed>hit+1) reposition(t,false);
        if(elapsed==hit) {
            anbula.swing(InteractionHand.MAIN_HAND);
            landed=anbula.distanceToSqr(t)<=5 && anbula.getSensing().hasLineOfSight(t) && anbula.doHurtTarget(t);
            if(landed && stage==3) t.knockback(.5,anbula.getX()-t.getX(),anbula.getZ()-t.getZ());
        }
        if(elapsed>=duration) {
            if(landed && stage<3 && anbula.distanceToSqr(t)<=5) begin(stage+1);
            else { stage=0; pause=landed?2:4; anbula.action(0); }
        }
    }
    private void reposition(LivingEntity target,boolean approaching) {
        var toward=target.position().subtract(anbula.position()).multiply(1,0,1).normalize();
        double distance=anbula.distanceToSqr(target);
        var side=new net.minecraft.world.phys.Vec3(-toward.z,0,toward.x).scale(((anbula.tickCount/30)%2==0?1:-1)*.09);
        var step=approaching && distance>2.2?toward.scale(.15):side;
        if(distance>7 && !approaching) { anbula.getNavigation().moveTo(target,1.45); return; }
        var floor=net.minecraft.core.BlockPos.containing(anbula.position().add(step).add(0,-.2,0));
        if(anbula.onGround() && anbula.level().hasChunkAt(floor) && anbula.level().noCollision(anbula,anbula.getBoundingBox().move(step))
            && !anbula.level().getBlockState(floor).getCollisionShape(anbula.level(),floor).isEmpty())
            anbula.setDeltaMovement(step.x,anbula.getDeltaMovement().y,step.z);
    }
    private void begin(int next) { stage=next; elapsed=0; landed=false; anbula.getNavigation().stop(); anbula.action(next); }
    public void onAttackHit() { }
    @Override public void stop() { super.stop(); stage=0; elapsed=0; pause=0; if(!anbula.isFaint()) anbula.action(0); }
    @Override public boolean requiresUpdateEveryTick() { return true; }
}
