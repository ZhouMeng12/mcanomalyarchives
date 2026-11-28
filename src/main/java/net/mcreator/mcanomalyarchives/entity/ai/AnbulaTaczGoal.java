package net.mcreator.mcanomalyarchives.entity.ai;
import java.util.EnumSet;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.mcreator.mcanomalyarchives.entity.AnbulaEntity;
import net.mcreator.mcanomalyarchives.compat.TaczCompat;
/** Gun operation and positioning run independently. TACZ owns actual fire-rate/reload/bolt restrictions.
 * Reference: TouhouLittleMaid TacInnerCompat and GunAttackStrafingTask (1.20 branch). */
public class AnbulaTaczGoal extends Goal {
    private final AnbulaEntity anbula;
    private ItemStack drawn=ItemStack.EMPTY;
    private boolean initialized;
    private final AnbulaGunProgress progress=new AnbulaGunProgress();
    private int nextShot, nextReload, visibleTicks, side=1, nextSide;
    private Vec3 lastSeen;
    private String type="rifle";
    public AnbulaTaczGoal(AnbulaEntity mob) { anbula=mob; setFlags(EnumSet.of(Flag.MOVE,Flag.LOOK)); }
    @Override public boolean canUse() {
        if(anbula.isRecoveringMove() || !anbula.isCombatActive() || !TaczCompat.isGun(anbula.getMainHandItem())) return false;
        LivingEntity t=anbula.getTarget();
        return t!=null && anbula.canAttack(t);
    }
    @Override public boolean canContinueToUse() { return canUse(); }
    @Override public void start() {
        if(!initialized) { TaczCompat.initializeShooter(anbula); initialized=true; }
        visibleTicks=0;
        // A short dodge must not redraw an already equipped gun or reset its reload.
        if(drawn!=anbula.getMainHandItem()) selectGun();
    }
    private void selectGun() {
        drawn=anbula.getMainHandItem(); type=TaczCompat.gunType(drawn).toLowerCase(java.util.Locale.ROOT);
        TaczCompat.reserveAmmo(drawn); TaczCompat.draw(anbula);
        nextShot=anbula.tickCount+TaczCompat.gunTimeTicks(drawn,"getDrawTime",8);
    }
    @Override public void tick() {
        LivingEntity target=anbula.getTarget();
        if(target==null) return;
        if(drawn!=anbula.getMainHandItem()) selectGun();
        boolean visible=anbula.getSensing().hasLineOfSight(target);
        if(!visible) {
            visibleTicks=0; TaczCompat.aim(anbula,false);
            if(lastSeen!=null) anbula.getNavigation().moveTo(lastSeen.x,lastSeen.y,lastSeen.z,1.25);
            return;
        }
        lastSeen=target.position(); visibleTicks++;
        double distance=anbula.distanceTo(target);
        var range=AnbulaGunTactics.range(type,target instanceof Warden || target.getMaxHealth()>=200);
        boolean reload=TaczCompat.isReloading(anbula);
        Vec3 aimPoint=target.position().add(0,AnbulaGunTactics.aimHeight(target.getBbHeight()),0);
        Vec3 delta=aimPoint.subtract(anbula.getEyePosition());
        float yaw=(float)-Math.toDegrees(Math.atan2(delta.x,delta.z));
        float pitch=(float)-Math.toDegrees(Math.atan2(delta.y,Math.sqrt(delta.x*delta.x+delta.z*delta.z)));
        anbula.getLookControl().setLookAt(aimPoint.x,aimPoint.y,aimPoint.z,60,60);
        anbula.setYRot(net.minecraft.util.Mth.rotLerp(.65f,anbula.getYRot(),yaw));
        anbula.yBodyRot=anbula.getYRot();
        boolean clear=clearShot(target);
        // Movement is never gated by firing cooldown: close threats force a retreat even while firing/reloading.
        if(AnbulaGunTactics.retreat(distance,range,reload)) retreat(target);
        else if(distance>range.far()) anbula.getNavigation().moveTo(target,1.25);
        else if(!clear) sidestep(target);
        else { anbula.getNavigation().stop(); anbula.getMoveControl().strafe(0,0); }
        if(reload) {
            TaczCompat.aim(anbula,false);
            if(progress.stalled("RELOADING",TaczCompat.reloadCountdown(anbula),anbula.tickCount)) recoverGun("frozen reload");
            return;
        }
        anbula.setSprinting(false);
        TaczCompat.aim(anbula,true);
        if(visibleTicks<2 || !clear || distance>32 || anbula.tickCount<nextShot) return;
        String result=TaczCompat.tryShoot(anbula,pitch,yaw);
        if("SUCCESS".equals(result)) {
            progress.clear(anbula.tickCount);
            nextShot=anbula.tickCount+AnbulaGunTactics.shotDelay(TaczCompat.fireMode(drawn));
        } else if("NO_AMMO".equals(result)) {
            if(anbula.tickCount>=nextReload) {
                TaczCompat.reserveAmmo(drawn); TaczCompat.tryReload(anbula); nextReload=anbula.tickCount+20;
            }
            if(progress.stalled("NO_AMMO",TaczCompat.getAmmoCount(drawn),anbula.tickCount)) recoverGun("reload did not start");
        }
        else if("NEED_BOLT".equals(result)) {
            TaczCompat.bolt(anbula); nextShot=anbula.tickCount+TaczCompat.gunTimeTicks(drawn,"getBoltActionTime",10);
        } else if("NOT_DRAW".equals(result)) {
            TaczCompat.draw(anbula); nextShot=anbula.tickCount+TaczCompat.gunTimeTicks(drawn,"getDrawTime",8);
        } else if("OVERHEATED".equals(result)) { progress.clear(anbula.tickCount); nextShot=anbula.tickCount+10; }
        else if("IS_SPRINTING".equals(result)) { anbula.setSprinting(false); nextShot=anbula.tickCount+2; }
        else if("IS_DRAWING".equals(result) || "IS_BOLTING".equals(result) || "IS_RELOADING".equals(result)) {
            String method="IS_DRAWING".equals(result)?"getSynDrawCoolDown":"IS_BOLTING".equals(result)?"getSynIsBolting":"getSynReloadState";
            Object token=TaczCompat.operator(anbula,method,new Class<?>[0]);
            long value=token instanceof Number n?n.longValue():"IS_RELOADING".equals(result)?TaczCompat.reloadCountdown(anbula):0;
            int timeout="IS_BOLTING".equals(result)?Math.max(100,TaczCompat.gunTimeTicks(drawn,"getBoltActionTime",10)+40):100;
            if(progress.stalled(result,value,anbula.tickCount,timeout)) recoverGun(result);
        }
        else if(result==null || "ID_NOT_EXIST".equals(result) || "NOT_GUN".equals(result) || "UNKNOWN_FAIL".equals(result)) nextShot=anbula.tickCount+40;
    }
    private void recoverGun(String reason) {
        org.slf4j.LoggerFactory.getLogger(AnbulaTaczGoal.class).warn("Recovering stalled Anbula gun {}: {}",TaczCompat.getGunId(drawn),reason);
        TaczCompat.stop(anbula);
        TaczCompat.initializeShooter(anbula);
        progress.clear(anbula.tickCount);
        selectGun();
        nextReload=anbula.tickCount;
    }
    private void retreat(LivingEntity target) {
        Vec3 away=anbula.position().subtract(target.position()).multiply(1,0,1).normalize();
        Vec3 sideVector=new Vec3(-away.z,0,away.x);
        if(anbula.tickCount>=nextSide) { side=anbula.getRandom().nextBoolean()?1:-1; nextSide=anbula.tickCount+30; }
        Vec3[] candidates={away.scale(2.5).add(sideVector.scale(side)),sideVector.scale(side*2.5),sideVector.scale(-side*2.5)};
        for(Vec3 offset:candidates) if(safe(offset)) {
            anbula.getNavigation().stop();
            // MoveControl keeps normal collision/speed modifiers, unlike repeated raw velocity impulses.
            boolean backwards=offset.dot(away)>1;
            anbula.getMoveControl().strafe(backwards?-.9f:0,backwards?side*.2f:offset.dot(sideVector)>0?.7f:-.7f);
            return;
        }
        anbula.getNavigation().stop(); anbula.getMoveControl().strafe(0,0);
    }
    private void sidestep(LivingEntity target) { retreat(target); }
    private boolean safe(Vec3 offset) {
        for(int i=1;i<=5;i++) {
            Vec3 part=offset.scale(i/5.0);
            BlockPos floor=BlockPos.containing(anbula.position().add(part).add(0,-.2,0));
            if(!anbula.level().hasChunkAt(floor) || !anbula.level().noCollision(anbula,anbula.getBoundingBox().move(part))
                || anbula.level().getBlockState(floor).getCollisionShape(anbula.level(),floor).isEmpty()
                || !anbula.level().getFluidState(floor.above()).isEmpty()) return false;
        }
        return true;
    }
    private boolean clearShot(LivingEntity target) {
        Vec3 from=anbula.getEyePosition(),to=target.position().add(0,AnbulaGunTactics.aimHeight(target.getBbHeight()),0);
        for(LivingEntity e:anbula.level().getEntitiesOfClass(LivingEntity.class,anbula.getBoundingBox().expandTowards(to.subtract(from)).inflate(1)))
            if(e!=anbula && e!=target && !anbula.battleTarget(e) && e.getBoundingBox().inflate(.25).clip(from,to).isPresent()) return false;
        return true;
    }
    @Override public void stop() {
        anbula.getNavigation().stop(); anbula.getMoveControl().strafe(0,0);
        TaczCompat.aim(anbula,false);
        if(!anbula.isCombatActive() || drawn!=anbula.getMainHandItem()) {
            TaczCompat.stop(anbula); drawn=ItemStack.EMPTY; progress.clear(anbula.tickCount);
        }
    }
    @Override public boolean requiresUpdateEveryTick() { return true; }
}
