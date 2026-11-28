package net.mcreator.mcanomalyarchives.anomaly.bluehorse;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.util.RandomSource;
import net.mcreator.mcanomalyarchives.init.FieldAnomalies;

/** Timid, slow and non-hostile. One death explosion; meat is dropped after the blast. */
public final class BlueHorseEntity extends Horse {
    private boolean exploded;
    public BlueHorseEntity(EntityType<? extends Horse> type,Level level){super(type,level);}
    public static AttributeSupplier.Builder attributes(){return Horse.createBaseHorseAttributes().add(Attributes.MAX_HEALTH,24).add(Attributes.MOVEMENT_SPEED,.18).add(Attributes.JUMP_STRENGTH,.45);}
    @Override protected void randomizeAttributes(RandomSource random){}
    @Override protected void registerGoals(){
        goalSelector.addGoal(0,new FloatGoal(this));goalSelector.addGoal(1,new PanicGoal(this,1.1));
        goalSelector.addGoal(2,new AvoidEntityGoal<>(this,Player.class,9,.8,1.05,p->p instanceof Player player&&!player.isSpectator()&&!player.isCreative()));
        goalSelector.addGoal(4,new WaterAvoidingRandomStrollGoal(this,.6));goalSelector.addGoal(5,new RandomLookAroundGoal(this));
    }
    @Override public InteractionResult mobInteract(Player player,InteractionHand hand){return InteractionResult.PASS;}
    @Override public boolean isFood(net.minecraft.world.item.ItemStack stack){return false;}
    @Override public void die(DamageSource source){
        if(!isAlive()&&deathTime>0)return;
        super.die(source);
        if(level() instanceof ServerLevel server&&!exploded){
            exploded=true;
            net.mcreator.mcanomalyarchives.codex.CodexObservations.witness(this,"blue_horse_blast");
            server.explode(this,getX(),getY()+.5,getZ(),6f,Level.ExplosionInteraction.MOB);
            if(server.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DOMOBLOOT))spawnAtLocation(new net.minecraft.world.item.ItemStack(FieldAnomalies.BLUE_MEAT.get(),1+random.nextInt(3)));
        }
    }
    @Override public void addAdditionalSaveData(CompoundTag tag){super.addAdditionalSaveData(tag);tag.putBoolean("BlueHorseExploded",exploded);}
    @Override public void readAdditionalSaveData(CompoundTag tag){super.readAdditionalSaveData(tag);exploded=tag.getBoolean("BlueHorseExploded");}
}
