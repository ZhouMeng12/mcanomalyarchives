package net.mcreator.mcanomalyarchives.entity.ai;

import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import net.mcreator.mcanomalyarchives.entity.SmallStangeCloudEntity;
import net.mcreator.mcanomalyarchives.init.McanomalyarchivesModBlocks;
import net.mcreator.mcanomalyarchives.init.McanomalyarchivesModMobEffects;

/** Low addiction: hesitant backward steps, then slowly avert gaze along a safe escape. */
public class AvoidPoppyGoal extends Goal {
    private final Mob mob;
    private Vec3 danger;
    private long nextScan;
    private int age;
    private Path escape;

    public AvoidPoppyGoal(Mob mob) {
        this.mob = mob;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override public boolean canUse() {
        if (!canResist() || mob.getTarget() != null || mob.level().getGameTime() < nextScan) return false;
        nextScan = mob.level().getGameTime() + 20;
        danger = findDanger();
        return danger != null;
    }

    @Override public boolean canContinueToUse() {
        return mob.getTarget() == null && danger != null && age < 80
            && (mob.getEffect(McanomalyarchivesModMobEffects.ADDICTE) == null || canResist())
            && mob.distanceToSqr(danger) < 900;
    }

    private boolean canResist() {
        var effect = mob.getEffect(McanomalyarchivesModMobEffects.ADDICTE);
        return effect != null && effect.getAmplifier() < 3;
    }

    @Override public void start() { age = 0; planEscape(); }

    @Override public void tick() {
        age++;
        Vec3 away = mob.position().subtract(danger).multiply(1, 0, 1);
        if (away.lengthSqr() < .01) away = new Vec3(1, 0, 0);
        if (age <= 20) {
            mob.getNavigation().stop();
            // Back away while still struggling to stop looking at the source.
            float yaw = (float)(Math.toDegrees(Math.atan2(-away.z, -away.x)) - 90);
            mob.setYRot(yaw);
            mob.setYBodyRot(yaw);
            mob.getLookControl().setLookAt(danger.x, danger.y, danger.z, 3, 3);
            Vec3 step = mob.position().add(away.normalize().scale(.6));
            boolean floor = !mob.level().getBlockState(BlockPos.containing(step.add(0,-1,0))).isAir();
            boolean free = mob.level().noCollision(mob, mob.getBoundingBox().move(away.normalize().scale(.3)));
            mob.getMoveControl().strafe(floor && free ? -.25f : 0, 0);
        } else {
            Vec3 look = mob.getEyePosition().add(away.normalize().scale(4));
            mob.getLookControl().setLookAt(look.x, look.y, look.z, 3, 3);
            if (age == 21 || age % 20 == 0) planEscape();
        }
    }

    private void planEscape() {
        Vec3 away = mob.position().subtract(danger).multiply(1, 0, 1);
        if (away.lengthSqr() < .01) away = new Vec3(1, 0, 0);
        away = away.normalize().scale(8);
        escape = null;
        for (float angle : new float[]{0, .65f, -.65f, 1.2f, -1.2f}) {
            Vec3 point = mob.position().add(away.yRot(angle));
            for (int dy : new int[]{0, 1, -1, -2}) {
                Path candidate = mob.getNavigation().createPath(BlockPos.containing(point.add(0, dy, 0)), 0);
                if (candidate != null && candidate.canReach()) { escape = candidate; break; }
            }
            if (escape != null) break;
        }
        if (escape != null) mob.getNavigation().moveTo(escape, .45);
        else mob.getNavigation().stop(); // A blocked escape must not prevent looking away.
    }

    private Vec3 findDanger() {
        Vec3 closest = null;
        double distance = Double.MAX_VALUE;
        for (BlockPos pos : BlockPos.betweenClosed(mob.blockPosition().offset(-6,-3,-6), mob.blockPosition().offset(6,3,6))) {
            if (!mob.level().hasChunkAt(pos)) continue;
            var block = mob.level().getBlockState(pos).getBlock();
            if (block != McanomalyarchivesModBlocks.CORN_POPPY.get() && block != McanomalyarchivesModBlocks.SAD_POPPY.get()) continue;
            Vec3 point = Vec3.atCenterOf(pos);
            double d = mob.distanceToSqr(point);
            if (d < distance) { closest = point; distance = d; }
        }
        for (var cloud : mob.level().getEntitiesOfClass(SmallStangeCloudEntity.class, mob.getBoundingBox().inflate(24))) {
            if (cloud.isRed() && mob.hasLineOfSight(cloud) && mob.distanceToSqr(cloud) < distance) {
                closest = cloud.position(); distance = mob.distanceToSqr(cloud);
            }
        }
        return closest;
    }

    @Override public void stop() {
        danger = null; escape = null;
        mob.getNavigation().stop();
        mob.getMoveControl().strafe(0, 0);
        mob.getPersistentData().putLong("PoppyAvoidUntil", mob.level().getGameTime() + 200);
    }
}
