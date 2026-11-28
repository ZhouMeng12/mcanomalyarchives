package net.mcreator.mcanomalyarchives.anomaly.poppy;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.BlockPos;
import net.mcreator.mcanomalyarchives.init.*;

/** A persistent non-looting corpse. The face flower remains infectious until it roots in the ground. */
public final class PoppyCorpseEntity extends Entity {
    private static final EntityDataAccessor<String> SKIN=SynchedEntityData.defineId(PoppyCorpseEntity.class,EntityDataSerializers.STRING);
    private int decay;
    public PoppyCorpseEntity(EntityType<? extends PoppyCorpseEntity> type,Level level){super(type,level);setInvulnerable(true);}
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder){builder.define(SKIN,"minecraft:textures/entity/player/wide/steve.png");}
    public String skin(){return entityData.get(SKIN);}
    public Vec3 flower(){return position().add(0,.32,0);}
    public static void spawn(LivingEntity victim){
        if(!(victim.level() instanceof ServerLevel level)||victim.getPersistentData().getBoolean("PoppyCorpseCreated"))return;
        var corpse=FieldAnomalies.POPPY_CORPSE.get().create(level);if(corpse==null)return;
        corpse.moveTo(victim.getX(),victim.getY(),victim.getZ(),victim.getYRot(),0);
        String id=net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(victim.getType()).getPath();
        String skin=switch(id){case "svan"->"swan";case "suoer","jielade","weikeduo"->id;default->null;};
        if(skin!=null)corpse.entityData.set(SKIN,"mcanomalyarchives:textures/entities/"+skin+".png");
        if(level.addFreshEntity(corpse)){victim.getPersistentData().putBoolean("PoppyCorpseCreated",true);net.mcreator.mcanomalyarchives.codex.CodexObservations.witness(corpse,"poppy_bloom");}
    }
    public static PoppyCorpseEntity looking(LivingEntity viewer){
        return viewer.level().getEntitiesOfClass(PoppyCorpseEntity.class,viewer.getBoundingBox().inflate(5),c->!c.isRemoved()
            &&c.flower().distanceToSqr(viewer.getEyePosition())<=25&&c.flower().subtract(viewer.getEyePosition()).normalize().dot(viewer.getLookAngle())>.96
            &&viewer.level().clip(new net.minecraft.world.level.ClipContext(viewer.getEyePosition(),c.flower(),net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,viewer)).getType()==net.minecraft.world.phys.HitResult.Type.MISS)
            .stream().min(java.util.Comparator.comparingDouble(viewer::distanceToSqr)).orElse(null);
    }
    @Override public void tick(){
        super.tick();if(!(level() instanceof ServerLevel level))return;
        setDeltaMovement(getDeltaMovement().add(0,-.04,0));move(MoverType.SELF,getDeltaMovement());setDeltaMovement(onGround()?Vec3.ZERO:getDeltaMovement().scale(.98));
        if(getY()<level.getMinBuildHeight()){setPos(getX(),level.getMinBuildHeight()+1,getZ());setDeltaMovement(Vec3.ZERO);}
        decay=Math.min(2400,decay+1);
        if(decay>=2400&&tickCount%20==0){
            BlockPos p=blockPosition();if(level.getBlockState(p).isAir()&&!level.getBlockState(p.below()).isAir()){
                level.setBlock(p,McanomalyarchivesModBlocks.CORN_POPPY.get().defaultBlockState(),3);
                if(level.getBlockState(p).is(McanomalyarchivesModBlocks.CORN_POPPY.get()))discard();
            }
        }
    }
    @Override protected void readAdditionalSaveData(CompoundTag tag){decay=Math.clamp(tag.getInt("Decay"),0,2400);if(tag.contains("Skin"))entityData.set(SKIN,tag.getString("Skin"));}
    @Override protected void addAdditionalSaveData(CompoundTag tag){tag.putInt("Decay",decay);tag.putString("Skin",skin());}
    @Override public boolean isPickable(){return false;}
    @Override public boolean isPushable(){return false;}
    @Override public boolean hurt(net.minecraft.world.damagesource.DamageSource source,float amount){return false;}
}
