package net.mcreator.mcanomalyarchives.entity;

import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.*;
import net.mcreator.mcanomalyarchives.entity.ai.*;
import net.mcreator.mcanomalyarchives.effect.GiftEffect;
import java.util.*;

/** Controllable crew members share interaction and dialogue lifecycle with Svan. */
public final class ArchiveCrewEntity extends ControllableMonster {
    public ArchiveCrewEntity(EntityType<ArchiveCrewEntity> type,Level level){super(type,level);xpReward=0;}
    @Override protected void registerGoals(){
        super.registerGoals();
        goalSelector.addGoal(0,new FloatGoal(this));
        goalSelector.addGoal(1,new MeleeAttackGoal(this,1.1,false));
        goalSelector.addGoal(2,new AvoidPoppyGoal(this));
        goalSelector.addGoal(3, new WatchCornPoppyGoal(this));
        goalSelector.addGoal(4,new StayGoal(this));
        goalSelector.addGoal(5,new FollowPlayerGoal(this));
        goalSelector.addGoal(6,new ControlledWanderGoal(this,1));
        goalSelector.addGoal(7,new RandomLookAroundGoal(this));
        targetSelector.addGoal(1,new HurtByTargetGoal(this));
    }
    @Override protected Map<Item,GiftEffect> getGiftEffects(){
        return Map.of(Items.BREAD,(player,npc,gift)->npc.heal(5));
    }
    public static AttributeSupplier.Builder attributes(){
        return Mob.createMobAttributes().add(Attributes.MOVEMENT_SPEED,.3).add(Attributes.MAX_HEALTH,20)
            .add(Attributes.ATTACK_DAMAGE,3).add(Attributes.FOLLOW_RANGE,24).add(Attributes.STEP_HEIGHT,.6);
    }
    @Override public net.minecraft.sounds.SoundEvent getHurtSound(net.minecraft.world.damagesource.DamageSource source){return net.minecraft.sounds.SoundEvents.GENERIC_HURT;}
    @Override public net.minecraft.sounds.SoundEvent getDeathSound(){return net.minecraft.sounds.SoundEvents.GENERIC_DEATH;}
}
