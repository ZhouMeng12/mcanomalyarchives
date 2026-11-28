package net.mcreator.mcanomalyarchives.entity.ai;
import java.util.EnumSet;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.BlockPos;
import net.mcreator.mcanomalyarchives.entity.AnbulaEntity;
/** Grounded, collision-aware dodge with a short visible anticipation. No teleport or invulnerability. */
public class AnbulaDodgeGoal extends Goal {
    private final AnbulaEntity mob;
    private int nextDodge, ticks, pose, damageStamp;
    private Vec3 step;
    public AnbulaDodgeGoal(AnbulaEntity m) { mob=m; setFlags(EnumSet.of(Flag.MOVE)); }
    @Override public boolean canUse() {
        if (mob.isRecoveringMove()) return false;
        if(!mob.isCombatActive() || !mob.onGround() || mob.tickCount<nextDodge || mob.isInWater()) return false;
        LivingEntity t=mob.getTarget();
        if(t==null || !mob.canAttack(t)) return false;
        double distance=mob.distanceToSqr(t);
        boolean approaching=t.getDeltaMovement().dot(mob.position().subtract(t.position()))>.015;
        boolean hunting=t instanceof net.minecraft.world.entity.Mob enemy && enemy.getTarget()==mob;
        boolean threat=distance<10 && (t.swinging || hunting && (approaching || distance<5.5)
            || mob.tickCount-mob.getLastHurtByMobTimestamp()<8);
        for(Projectile p:mob.level().getEntitiesOfClass(Projectile.class,mob.getBoundingBox().inflate(5),p->p.getOwner()!=mob)) {
            if(p.getDeltaMovement().normalize().dot(mob.getEyePosition().subtract(p.position()).normalize())>.85) threat=true;
        }
        if(!threat) return false;
        // Failed reactions retry soon; only a successful dodge consumes the full cooldown.
        nextDodge=mob.tickCount+6;
        if(mob.getRandom().nextFloat()>(mob.isBerserk()?.9f:.8f)) return false;
        Vec3 toward=t.position().subtract(mob.position()).multiply(1,0,1).normalize();
        Vec3 side=new Vec3(-toward.z,0,toward.x);
        int sign=mob.getRandom().nextBoolean()?1:-1;
        Vec3[] choices={side.scale(sign),side.scale(-sign),toward.scale(-1)};
        for(int i=0;i<choices.length;i++) {
            Vec3 travel=choices[i].scale(i==2?1:1.4);
            if(safe(travel)) { nextDodge=mob.tickCount+(mob.isBerserk()?18:24); step=travel.scale(1.0/6); pose=i==2?6:((i==0?sign:-sign)>0?4:5); return true; }
        }
        return false;
    }
    private boolean safe(Vec3 travel) {
        for(int i=1;i<=6;i++) {
            Vec3 delta=travel.scale(i/6.0);
            if(!mob.level().noCollision(mob,mob.getBoundingBox().move(delta))) return false;
            BlockPos floor=BlockPos.containing(mob.position().add(delta).add(0,-.2,0));
            if(!mob.level().hasChunkAt(floor) || mob.level().getBlockState(floor).getCollisionShape(mob.level(),floor).isEmpty()) return false;
        }
        return true;
    }
    @Override public void start() { ticks=0; damageStamp=mob.getLastHurtByMobTimestamp(); mob.getNavigation().stop(); mob.action(pose); }
    @Override public boolean canContinueToUse() { return mob.isCombatActive() && ticks<12; }
    @Override public void tick() {
        ticks++;
        if(ticks>=3 && ticks<9 && safe(step)) mob.setDeltaMovement(step.x,mob.getDeltaMovement().y,step.z);
        else mob.setDeltaMovement(0,mob.getDeltaMovement().y,0);
    }
    @Override public void stop() {
        if(ticks>=12 && damageStamp==mob.getLastHurtByMobTimestamp() && mob.getTarget()!=null && mob.distanceToSqr(mob.getTarget())<=5 ) mob.readyCounter();
        mob.setDeltaMovement(0,mob.getDeltaMovement().y,0); if(!mob.isFaint()) mob.action(0); }
    @Override public boolean requiresUpdateEveryTick() { return true; }
}
