package net.mcreator.mcanomalyarchives.anomaly.world;

import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;

/** A persistent black-hole event; neither its lifetime nor its address depends on the named animal. */
public final class WorldGateEntity extends Entity {
    private static final org.slf4j.Logger LOG=com.mojang.logging.LogUtils.getLogger();
    private static final EntityDataAccessor<Integer> AGE=SynchedEntityData.defineId(WorldGateEntity.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> READY=SynchedEntityData.defineId(WorldGateEntity.class,EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> MOVING=SynchedEntityData.defineId(WorldGateEntity.class,EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> PULSE=SynchedEntityData.defineId(WorldGateEntity.class,EntityDataSerializers.INT);
    private WorldFlight flight;
    private int slot=-1,lastSoundAge=-1;
    private boolean exit;
    private UUID anchor;
    private WorldTransfer terrain;
    private WorldEntityTransfer entities;
    public WorldGateEntity(EntityType<? extends WorldGateEntity> type,Level level){super(type,level);setNoGravity(true);}
    @Override protected void defineSynchedData(SynchedEntityData.Builder b){b.define(AGE,0);b.define(READY,false);b.define(MOVING,false);b.define(PULSE,0);}
    public int age(){return entityData.get(AGE);}
    public boolean ready(){return entityData.get(READY);}
    public int mergePulse(){return entityData.get(PULSE);}
    public boolean moving(){return entityData.get(MOVING);}
    public int slot(){return slot;}
    public void setup(int id,boolean returning,LivingEntity source){slot=id;exit=returning;anchor=source==null?null:source.getUUID();if(returning)complete();}
    void complete(){entityData.set(AGE,WorldRules.FORM_TICKS);entityData.set(READY,true);}
    @Override public boolean isPickable(){return false;}
    @Override public boolean isPushable(){return false;}
    @Override public AABB getBoundingBoxForCulling(){return getBoundingBox().inflate(ready()?2:WorldRules.RADIUS*2.5);}
    @Override public boolean shouldRenderAtSqrDistance(double distance){return distance<512*512;}
    @Override public void tick(){
        super.tick();if(!(level() instanceof ServerLevel level))return;
        if(mergePulse()>0)entityData.set(PULSE,mergePulse()-1);
        var room=WorldRooms.get(level.getServer()).room(slot);if(room==null){discard();return;}
        var rooms=WorldRooms.get(level.getServer());
        if(rooms.recalled(slot)||(rooms.primary(slot)!=slot&&rooms.joined(slot))){discard();return;}
        if(rooms.recalling(slot))return;
        if(room.ready()&&!ready())complete();
        if(!exit&&ready()&&rooms.primary(slot)!=slot){
            entityData.set(MOVING,true);
            try{
                if(flight==null)flight=new WorldFlight(level,this);
                if(flight.advance()){
                    var pocket=level.getServer().getLevel(WorldService.DIMENSION);pocket.save(null,true,false);level.save(null,true,false);
                    WorldTransfer.write(WorldRecall.directory(level.getServer(),slot).resolve("flight-committed.nbt"),new CompoundTag());
                    rooms.merge(slot);level.getServer().overworld().getDataStorage().save();
                    if(level.getEntity(WorldService.entryId(rooms.primary(slot))) instanceof WorldGateEntity primary)primary.entityData.set(PULSE,24);
                    for(ServerPlayer p:level.players())if(p.distanceToSqr(this)<96*96)net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(p,new net.mcreator.mcanomalyarchives.network.StrangeTreeQuakePacket((float)(.12*(1-p.distanceTo(this)/96)),20));
                    level.playSound(null,blockPosition(),SoundEvents.END_PORTAL_SPAWN,SoundSource.AMBIENT,6f,.65f);
                    level.sendParticles(ParticleTypes.FLASH,getX(),getY()+.5,getZ(),1,0,0,0,0);
                    discard();
                }
            }catch(Exception failure){if(tickCount%200==0)LOG.error("World flight {} paused: {}",slot,failure.toString());}
            return;
        }
        if(!ready()){
            if(tickCount%20==0)level.getChunkSource().addRegionTicket(TicketType.PORTAL,new net.minecraft.world.level.ChunkPos(blockPosition()),2,blockPosition());
            ServerLevel pocket=level.getServer().getLevel(WorldService.DIMENSION);if(pocket==null)return;
            try{
                if(terrain==null){
                    // Save the allocation before the first destructive world change.
                    level.getServer().overworld().getDataStorage().save();
                    WorldIsland.finish(pocket,slot);
                    terrain=new WorldTransfer(level,pocket,slot,blockPosition());
                    entities=new WorldEntityTransfer(level,pocket,this,terrain.directory);
                }
                birthSound(level,age());
                if(!entities.recover())return;
                if(age()>=WorldRules.WARNING){
                    int radius=WorldRules.captureRadius(age());
                    // Entities go first, so deleting the floor cannot kill them or drop their contents.
                    if(!entities.swallow(radius))return;
                    if(!terrain.advance(radius))return;
                }
                if(age()<WorldRules.FORM_TICKS)entityData.set(AGE,age()+1);
                if(age()%4==0){
                    double a=age()*.24,r=WorldRules.radius(age())*1.2;
                    level.sendParticles(ParticleTypes.REVERSE_PORTAL,getX()+Math.cos(a)*r,getY()+.5,getZ()+Math.sin(a)*r,8,.5,.6,.5,.06);
                }
                if(WorldRules.ready(age(),terrain.complete())){
                    if(!terrain.resumeSchedules())return;
                    terrain.commit();
                    WorldRooms.get(level.getServer()).complete(slot);
                    level.getServer().overworld().getDataStorage().save();
                    complete();anchor=null;
                    level.playSound(null,blockPosition(),SoundEvents.END_PORTAL_SPAWN,SoundSource.AMBIENT,8f,.55f);
                }
            }catch(Exception failure){
                // No destructive fallback: a failed batch is retried with the durable originals retained.
                if(tickCount%200==0)LOG.error("World event {} paused at age {}: {}",slot,age(),failure.toString());
            }
        }
        if(ready())for(ServerPlayer player:level.getEntitiesOfClass(ServerPlayer.class,getBoundingBox().inflate(.15))){
            if(!player.isAlive()||player.isSpectator()||WorldService.coolingDown(player))continue;
            if(player.getBoundingBox().distanceToSqr(position().add(0,.5,0))<=.25){
                if(exit)WorldService.leave(player,slot);else WorldService.enter(player,slot);
            }
        }
    }
    private void birthSound(ServerLevel level,int age){
        if(lastSoundAge==age)return;lastSoundAge=age;
        if(age<WorldRules.WARNING){
            float pressure=age/(float)WorldRules.WARNING;
            // Irregular tremors accelerate towards collapse; no HUD text or numerical warning.
            boolean pulse=age==0||age==40||age==80||age==104||age==128||age==140||age==152;
            if(pulse){
                level.playSound(null,blockPosition(),SoundEvents.BEACON_AMBIENT,SoundSource.AMBIENT,2f+4f*pressure,.8f-.35f*pressure);
                for(ServerPlayer player:level.players()){
                    double distance=player.distanceTo(this);
                    if(distance<128)net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player,
                        new net.mcreator.mcanomalyarchives.network.StrangeTreeQuakePacket((float)((.025+.14*pressure*pressure)*(1-distance/128)),12));
                }
                level.sendParticles(ParticleTypes.ASH,getX(),getY()+.5,getZ(),12+(int)(pressure*24),2+pressure*4,.5+pressure,2+pressure*4,.015);
            }
        }
        SoundEvent sound=age==0?SoundEvents.BEACON_ACTIVATE:age==WorldRules.WARNING?SoundEvents.END_PORTAL_SPAWN:
            age==WorldRules.WARNING+WorldRules.EXPAND+WorldRules.HOLD?SoundEvents.GENERIC_EXPLODE.value():age%60==0?SoundEvents.AMETHYST_BLOCK_RESONATE:null;
        if(sound!=null)level.playSound(null,blockPosition(),sound,SoundSource.AMBIENT,6f,.5f);
        if(age==WorldRules.WARNING||age==WorldRules.WARNING+WorldRules.EXPAND+WorldRules.HOLD)
            for(ServerPlayer player:level.players()){
                double d=player.distanceTo(this);if(d<192)net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player,
                    new net.mcreator.mcanomalyarchives.network.StrangeTreeQuakePacket((float)(.22*(1-d/192)),30));
            }
    }
    @Override protected void addAdditionalSaveData(CompoundTag t){
        t.putInt("Version",2);t.putInt("Slot",slot);t.putInt("Age",age());t.putBoolean("Ready",ready());t.putBoolean("Exit",exit);if(anchor!=null)t.putUUID("Anchor",anchor);
    }
    @Override protected void readAdditionalSaveData(CompoundTag t){
        slot=t.contains("Slot")?t.getInt("Slot"):-1;exit=t.getBoolean("Exit");
        entityData.set(AGE,t.getBoolean("Ready")?WorldRules.FORM_TICKS:Math.clamp(t.getInt("Age"),0,WorldRules.FORM_TICKS));entityData.set(READY,t.getBoolean("Ready"));
        anchor=t.hasUUID("Anchor")?t.getUUID("Anchor"):null;
    }
}
