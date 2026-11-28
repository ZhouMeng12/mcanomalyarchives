package net.mcreator.mcanomalyarchives.anomaly.world;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.*;

/** Vanilla dimension transitions retain entity UUID, equipment, health and passenger trees. */
final class WorldEntityTransfer {
    static final String HELD="WorldTransferHeld";
    private final ServerLevel source,target;
    private final WorldGateEntity gate;
    private final Path directory;
    private final String prefix;
    private final ArrayDeque<Path> recovery=new ArrayDeque<>();
    WorldEntityTransfer(ServerLevel source,ServerLevel target,WorldGateEntity gate,Path directory) throws IOException {
        this(source,target,gate,directory,false);
    }
    WorldEntityTransfer(ServerLevel source,ServerLevel target,WorldGateEntity gate,Path directory,boolean flight) throws IOException {
        this.source=source;this.target=target;this.gate=gate;this.directory=directory;prefix=flight?"flight-entity-":"entity-";
        if(!Files.exists(directory.resolve(flight?"flight-committed.nbt":"committed.nbt")))try(var paths=Files.list(directory)){
            paths.filter(p->p.getFileName().toString().startsWith(prefix)&&p.toString().endsWith(".nbt")).forEach(recovery::add);
        }
    }
    boolean recover() throws IOException {
        if(recovery.isEmpty())return true;
        CompoundTag n=WorldTransfer.read(recovery.peek());UUID id=n.getUUID("UUID");
        Vec3 to=new Vec3(n.getDouble("X"),n.getDouble("Y"),n.getDouble("Z"));
        CompoundTag saved=n.getCompound("Entity");ListTag pos=saved.getList("Pos",Tag.TAG_DOUBLE);
        BlockPos from=BlockPos.containing(pos.getDouble(0),pos.getDouble(1),pos.getDouble(2));
        if(!loaded(source,from)||!loaded(target,BlockPos.containing(to)))return false;
        Entity old=source.getEntity(id),existing=target.getEntity(id);
        if(existing!=null){if(old!=null)old.getSelfAndPassengers().toList().forEach(Entity::discard);}
        else if(old!=null){move(old,to);}
        else {
            Entity restored=EntityType.loadEntityRecursive(saved,target,e->{e.moveTo(to.x,to.y,to.z,e.getYRot(),e.getXRot());return e;});
            if(restored==null||!target.tryAddFreshEntityWithPassengers(restored))throw new IOException("Cannot recover world entity "+id);
        }
        recovery.remove();return recovery.isEmpty();
    }
    static boolean loaded(ServerLevel level,BlockPos p){
        ChunkPos chunk=new ChunkPos(p);level.getChunkSource().addRegionTicket(TicketType.PORTAL,chunk,2,p);
        level.getChunkAt(p);return level.areEntitiesLoaded(chunk.toLong());
    }
    boolean swallow(int radius) throws IOException {
        BlockPos origin=gate.blockPosition(),destination=WorldRooms.get(source.getServer()).center(gate.slot());
        return swallow(radius,p->p.subtract(Vec3.atLowerCornerOf(origin)).add(Vec3.atLowerCornerOf(destination)));
    }
    boolean swallow(int radius,java.util.function.Function<Vec3,Vec3> mapping) throws IOException {
        Vec3 center=gate.position().add(0,.5,0);
        // Load the affected entity sections before scanning: unloaded mobs must not be left behind.
        BlockPos o=gate.blockPosition();boolean loaded=true;
        for(int x=(o.getX()-radius)>>4;x<=(o.getX()+radius)>>4;x++)for(int z=(o.getZ()-radius)>>4;z<=(o.getZ()+radius)>>4;z++)
            loaded&=loaded(source,new BlockPos(x*16,o.getY(),z*16));
        if(!loaded)return false;
        int count=0;
        for(Entity e:source.getEntities(gate,new AABB(center,center).inflate(radius+2),e->!(e instanceof WorldGateEntity))){
            if(e.isRemoved()||e.getBoundingBox().distanceToSqr(center)>radius*radius)continue;
            Entity root=e instanceof net.neoforged.neoforge.entity.PartEntity<?> part?part.getParent().getRootVehicle():e.getRootVehicle();if(root instanceof WorldGateEntity||root.isRemoved())continue;
            // Players use the safe landing while terrain is incomplete, including player passengers.
            for(Entity rider:root.getSelfAndPassengers().toList())if(rider instanceof ServerPlayer p)WorldService.capture(p,gate.slot());
            if(root instanceof ServerPlayer||root.isRemoved())continue;
            Vec3 to=mapping.apply(root.position());
            if(WorldRooms.get(source.getServer()).isDirty())source.getServer().overworld().getDataStorage().save();
            if(!loaded(target,BlockPos.containing(to)))return false;
            root.getSelfAndPassengers().forEach(e2->{WorldService.restoreAnchor(e2);mark(e2,gate.slot());hold(e2,gate.slot());});
            CompoundTag snapshot=new CompoundTag();
            if(!root.save(snapshot)){
                root.saveWithoutId(snapshot);snapshot.putString("id",net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(root.getType()).toString());
            }
            CompoundTag record=new CompoundTag();record.putUUID("UUID",root.getUUID());record.putDouble("X",to.x);record.putDouble("Y",to.y);record.putDouble("Z",to.z);record.put("Entity",snapshot);
            WorldTransfer.write(directory.resolve(prefix+root.getUUID()+".nbt"),record);
            move(root,to);if(++count>=32)return false;
        }
        return true;
    }
    private void move(Entity entity,Vec3 to) throws IOException { moveTo(entity,target,to); }
    static void moveTo(Entity entity,ServerLevel target,Vec3 to) throws IOException {
        CompoundTag snapshot=new CompoundTag();if(!entity.save(snapshot)){entity.saveWithoutId(snapshot);snapshot.putString("id",net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString());}
        Entity moved=entity.changeDimension(new DimensionTransition(target,to,Vec3.ZERO,entity.getYRot(),entity.getXRot(),DimensionTransition.DO_NOTHING));
        if(moved==null&&!entity.isRemoved()){
            // Some entities refuse portals. Recreate their full saved state, verify, then remove originals.
            Entity copy=EntityType.loadEntityRecursive(snapshot,target,e->{e.moveTo(to.x,to.y,to.z,e.getYRot(),e.getXRot());return e;});
            if(copy!=null&&target.tryAddFreshEntityWithPassengers(copy))entity.getSelfAndPassengers().toList().forEach(Entity::discard);
        }
        if(target.getEntity(entity.getUUID())==null)throw new IOException("Dimension transfer refused for "+entity.getUUID());
    }
    static final String OWNER="WorldEventOwner";
    static void mark(Entity e,int slot){
        var n=e.getPersistentData();n.putInt(OWNER,slot);n.putDouble("WorldOriginX",e.getX());n.putDouble("WorldOriginY",e.getY());n.putDouble("WorldOriginZ",e.getZ());
    }
    private static void hold(Entity e,int slot){
        if(e.getPersistentData().contains(HELD))return;
        var n=e.getPersistentData();n.putInt(HELD,slot);n.putBoolean("WorldHeldGravity",e.isNoGravity());n.putBoolean("WorldHeldInvulnerable",e.isInvulnerable());
        n.putBoolean("WorldHeldAI",e instanceof Mob mob&&mob.isNoAi());
        n.putDouble("WorldHeldVX",e.getDeltaMovement().x);n.putDouble("WorldHeldVY",e.getDeltaMovement().y);n.putDouble("WorldHeldVZ",e.getDeltaMovement().z);
        if(e instanceof net.minecraft.world.entity.item.ItemEntity item){var saved=new CompoundTag();item.saveWithoutId(saved);n.putInt("WorldHeldPickup",saved.getShort("PickupDelay"));item.setPickUpDelay(32767);}
        e.setNoGravity(true);e.setInvulnerable(true);e.setDeltaMovement(Vec3.ZERO);e.fallDistance=0;if(e instanceof Mob mob)mob.setNoAi(true);
    }
    static void release(Entity e){
        var n=e.getPersistentData();e.setDeltaMovement(n.getDouble("WorldHeldVX"),n.getDouble("WorldHeldVY"),n.getDouble("WorldHeldVZ"));n.remove("WorldHeldVX");n.remove("WorldHeldVY");n.remove("WorldHeldVZ");e.setNoGravity(n.getBoolean("WorldHeldGravity"));e.setInvulnerable(n.getBoolean("WorldHeldInvulnerable"));
        if(e instanceof net.minecraft.world.entity.item.ItemEntity item){item.setPickUpDelay(n.getInt("WorldHeldPickup"));n.remove("WorldHeldPickup");}
        if(e instanceof Mob mob)mob.setNoAi(n.getBoolean("WorldHeldAI"));n.remove(HELD);n.remove("WorldHeldGravity");n.remove("WorldHeldInvulnerable");n.remove("WorldHeldAI");
    }
}
