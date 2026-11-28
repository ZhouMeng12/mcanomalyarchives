package net.mcreator.mcanomalyarchives.anomaly.world;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.*;
import net.minecraft.resources.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.JukeboxBlockEntity;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.mcreator.mcanomalyarchives.anomaly.rewind.DiscUsageData;
import net.mcreator.mcanomalyarchives.item.NegativeMusicDiscItem;
import net.mcreator.mcanomalyarchives.network.RewindVisualPacket;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

/** Undo only the newest migration. Reverse transfers move live contents, never mint a second inventory. */
@EventBusSubscriber(modid="mcanomalyarchives")
public final class WorldRecall {
    private static final Map<MinecraftServer,Map<Integer,Job>> JOBS=new IdentityHashMap<>();
    static Path directory(MinecraftServer server,int slot){return server.getWorldPath(LevelResource.ROOT).resolve("data/named-world-transfers/"+slot);}
    static ServerLevel source(MinecraftServer server,WorldRooms.Room room){
        return server.getLevel(ResourceKey.create(Registries.DIMENSION,ResourceLocation.parse(room.dimension())));
    }
    public static boolean activate(ServerLevel level,JukeboxBlockEntity box){
        var rooms=WorldRooms.get(level.getServer());WorldRooms.Room room=null;
        if(level.dimension().equals(WorldService.DIMENSION)){
            for(var candidate:rooms.all())if(!rooms.recalled(candidate.slot())&&nearRegion(rooms,candidate.slot(),Vec3.atCenterOf(box.getBlockPos()))){room=rooms.latest(candidate.dimension());break;}
        }else room=rooms.latest(level.dimension().location().toString());
        if(room==null)return false;
        var primary=rooms.room(rooms.primary(room.slot()));
        if(!level.dimension().equals(WorldService.DIMENSION)){
            boolean nearby=box.getBlockPos().distToCenterSqr(room.x(),room.y(),room.z())<=256*256
                ||primary!=null&&box.getBlockPos().distToCenterSqr(primary.x(),primary.y(),primary.z())<=256*256;
            var gate=level.getEntity(WorldService.entryId(room.slot()));if(gate!=null)nearby|=gate.distanceToSqr(Vec3.atCenterOf(box.getBlockPos()))<=256*256;
            if(!nearby)return false;
        }
        if(rooms.recalling(room.slot()))return true;
        UUID disc=NegativeMusicDiscItem.identity(box.getTheItem());var usage=DiscUsageData.get(level);
        if(usage.used(disc)>=DiscUsageData.MAX_USES)return true;
        try{
            Path dir=directory(level.getServer(),room.slot());Files.createDirectories(dir);
            CompoundTag request=new CompoundTag();request.putUUID("Disc",disc);request.putUUID("Operation",UUID.randomUUID());
            WorldTransfer.write(dir.resolve("recall-request.nbt"),request);
            rooms.recall(room.slot());level.getServer().overworld().getDataStorage().save();
            box.getSongPlayer().stop(level,box.getBlockState());return true;
        }catch(IOException failure){net.mcreator.mcanomalyarchives.McanomalyarchivesMod.LOGGER.error("Cannot prepare world recall; original event retained",failure);return true;}
    }
    public static boolean tick(ServerLevel level){
        var server=level.getServer();var rooms=WorldRooms.get(server);boolean active=false;
        for(var room:rooms.all())if(!rooms.recalled(room.slot())){
            // A request file also repairs a crash between journal creation and SavedData publication.
            if(!rooms.recalling(room.slot())&&server.getTickCount()%100==0&&Files.exists(directory(server,room.slot()).resolve("recall-request.nbt")))rooms.recall(room.slot());
            if(!rooms.recalling(room.slot()))continue;
            if(level.dimension().equals(WorldService.DIMENSION)){active=true;continue;}
            if(!room.dimension().equals(level.dimension().location().toString()))continue;
            active=true;
            try{
                var jobs=JOBS.computeIfAbsent(server,k->new HashMap<>());Job job=jobs.get(room.slot());
                if(job==null){job=new Job(level,room);jobs.put(room.slot(),job);}
                if(job.advance()){jobs.remove(room.slot());}
            }catch(Exception failure){if(server.getTickCount()%200==0)net.mcreator.mcanomalyarchives.McanomalyarchivesMod.LOGGER.error("World recall {} paused; originals and reverse journal retained: {}",room.slot(),failure.toString());}
        }
        return active;
    }
    public static boolean frozen(net.minecraft.world.level.LevelAccessor level,BlockPos pos){
        if(!(level instanceof ServerLevel server)||!server.dimension().equals(WorldService.DIMENSION))return false;
        var rooms=WorldRooms.get(server.getServer());for(var room:rooms.all())
            if(rooms.recalling(room.slot())&&rooms.originalPosition(room.slot(),Vec3.atCenterOf(pos))!=null)return true;
        return false;
    }
    static double distanceToPath(Vec3 point,Vec3 from,Vec3 to){
        Vec3 line=to.subtract(from);double length=line.lengthSqr();
        if(length<1.0e-8)return point.distanceToSqr(from);
        double fraction=Math.clamp(point.subtract(from).dot(line)/length,0,1);
        return point.distanceToSqr(from.add(line.scale(fraction)));
    }
    private static boolean nearRegion(WorldRooms rooms,int slot,Vec3 point){
        for(BlockPos p:rooms.visibleRegions(slot))if(Math.abs(point.x-p.getX())<=104&&Math.abs(point.z-p.getZ())<=104)return true;return false;
    }
    static void returnOwned(Entity entity) throws IOException {
        var n=entity.getPersistentData();if(!n.contains(WorldEntityTransfer.OWNER))return;
        if(!(entity.level() instanceof ServerLevel level))return;
        var room=WorldRooms.get(level.getServer()).room(n.getInt(WorldEntityTransfer.OWNER));if(room==null)return;
        ServerLevel target=source(level.getServer(),room);if(target==null)throw new IOException("Original dimension unavailable");
        Vec3 pos=new Vec3(n.getDouble("WorldOriginX"),n.getDouble("WorldOriginY"),n.getDouble("WorldOriginZ"));
        if(!WorldEntityTransfer.loaded(target,BlockPos.containing(pos)))throw new IOException("Waiting for original entity chunk");
        if(n.contains(WorldEntityTransfer.HELD))WorldEntityTransfer.release(entity);
        if(entity instanceof ServerPlayer p)WorldService.returnPlayer(p,target,BlockPos.containing(pos));
        else if(entity.level()!=target){WorldEntityTransfer.moveTo(entity,target,pos);entity=target.getEntity(entity.getUUID());}
        else entity.moveTo(pos.x,pos.y,pos.z,entity.getYRot(),entity.getXRot());
        if(entity!=null){n=entity.getPersistentData();n.remove(WorldEntityTransfer.OWNER);n.remove("WorldOriginX");n.remove("WorldOriginY");n.remove("WorldOriginZ");}
    }
    @SubscribeEvent public static void generatedEntity(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent event){
        Entity e=event.getEntity();if(!(event.getLevel() instanceof ServerLevel level)||!level.dimension().equals(WorldService.DIMENSION)||e instanceof ServerPlayer||e instanceof WorldGateEntity||e.getPersistentData().contains(WorldEntityTransfer.OWNER))return;
        var rooms=WorldRooms.get(level.getServer());
        for(var room:rooms.all())if(!rooms.recalled(room.slot())&&!rooms.recalling(room.slot())){
            Vec3 original=rooms.originalPosition(room.slot(),e.position());if(original==null)continue;
            var n=e.getPersistentData();n.putInt(WorldEntityTransfer.OWNER,room.slot());n.putDouble("WorldOriginX",original.x);n.putDouble("WorldOriginY",original.y);n.putDouble("WorldOriginZ",original.z);break;
        }
    }
    @SubscribeEvent(priority=net.neoforged.bus.api.EventPriority.HIGHEST,receiveCanceled=true) public static void lateReturn(net.neoforged.neoforge.event.tick.EntityTickEvent.Pre event){
        Entity entity=event.getEntity();if(!(entity.level() instanceof ServerLevel level)||!entity.getPersistentData().contains(WorldEntityTransfer.OWNER))return;
        if(!WorldRooms.get(level.getServer()).recalled(entity.getPersistentData().getInt(WorldEntityTransfer.OWNER)))return;
        try{returnOwned(entity);if(entity.isRemoved())event.setCanceled(true);}catch(IOException failure){event.setCanceled(true);}
    }
    @SubscribeEvent public static void stopped(net.neoforged.neoforge.event.server.ServerStoppedEvent event){JOBS.remove(event.getServer());}

    private static final class Job {
        final ServerLevel source,pocket;
        final WorldRooms.Room room;
        final WorldRooms rooms;
        final Path dir;
        final CompoundTag request;
        final List<Path> batches,actors;
        final List<BlockPos> entityChunks=new ArrayList<>();
        int chunkIndex;
        WorldCollisionUndo collisionUndo;
        final List<BlockPos> cleanupCenters=new ArrayList<>();
        int cleanupRegion,cleanupCursor,cleanupSequence;
        int index,actorIndex,age;
        Job(ServerLevel source,WorldRooms.Room room) throws IOException {
            this.source=source;this.room=room;pocket=source.getServer().getLevel(WorldService.DIMENSION);rooms=WorldRooms.get(source.getServer());
            cleanupCenters.add(rooms.center(room.slot()));rooms.regions(room.slot()).stream().filter(p->!p.equals(rooms.center(room.slot()))).sorted(Comparator.comparingLong(BlockPos::asLong)).forEach(cleanupCenters::add);
            for(BlockPos c:cleanupCenters){
                int r=c.equals(rooms.center(room.slot()))?65:10;
                for(int x=(c.getX()-r)>>4;x<=(c.getX()+r)>>4;x++)for(int z=(c.getZ()-r)>>4;z<=(c.getZ()+r)>>4;z++)entityChunks.add(new BlockPos(x*16,128,z*16));
            }
            dir=directory(source.getServer(),room.slot());request=WorldTransfer.read(dir.resolve("recall-request.nbt"));
            try(var paths=Files.list(dir)){batches=paths.filter(p->{String f=p.getFileName().toString();return f.endsWith(".nbt")&&(f.startsWith("path-")||f.startsWith("blocks-")||f.startsWith("bridge-"));}).sorted(Comparator.reverseOrder()).toList();}
            try(var paths=Files.list(dir)){actors=paths.filter(p->{String f=p.getFileName().toString();return f.endsWith(".nbt")&&(f.startsWith("entity-")||f.startsWith("flight-entity-"));}).toList();}
        }
        boolean advance() throws IOException {
            age++;
            if(pocket==null)throw new IOException("Small world unavailable");
            if(age%5==0)visual(Math.min(50,(int)(50.0*index/Math.max(1,batches.size()))));
            if(age<20)return false;
            if(collisionUndo==null)collisionUndo=new WorldCollisionUndo(pocket,room.slot(),dir);
            if(!collisionUndo.advance())return false;
            if(index<batches.size()||cleanupRegion<cleanupCenters.size())evacuateSource();
            if(index<batches.size()){
                Path forward=batches.get(index);var batch=WorldTransfer.read(forward);String name=forward.getFileName().toString();
                if(name.startsWith("bridge-")){
                    var cells=batch.getList("Cells",Tag.TAG_COMPOUND);for(int i=0;i<cells.size();i++){
                        BlockPos p=BlockPos.of(cells.getCompound(i).getLong("To"));if(pocket.getBlockState(p).is(Blocks.OBSIDIAN))WorldTransfer.put(pocket,p,Blocks.AIR.defaultBlockState(),null);
                    }
                }else {
                    Path reverse=dir.resolve(String.format(Locale.ROOT,"return-%08d.nbt",index));CompoundTag returning;
                    if(Files.exists(reverse))returning=WorldTransfer.read(reverse);
                    else {
                        ListTag cells=batch.getList("Cells",Tag.TAG_COMPOUND),returns=new ListTag();
                        for(int i=0;i<cells.size();i++){
                            var cell=cells.getCompound(i);BlockPos from,to;
                            if(name.startsWith("blocks-")){
                                int p=cell.getInt("Offset");to=BlockPos.containing(room.x(),room.y(),room.z()).offset(WorldRules.x(p),WorldRules.y(p),WorldRules.z(p));from=rooms.center(room.slot()).offset(WorldRules.x(p),WorldRules.y(p),WorldRules.z(p));
                            }else{from=BlockPos.of(cell.getLong("To"));to=BlockPos.of(cell.getLong("From"));}
                            // Return what remains, including its live inventory. Do not recreate already consumed items.
                            if(!pocket.getBlockState(from).isAir())returns.add(WorldCells.capture(pocket,from,to));
                        }
                        returning=new CompoundTag();returning.put("Cells",returns);WorldTransfer.write(reverse,returning);
                    }
                    WorldCells.apply(pocket,source,returning);
                }
                index++;return false;
            }
            if(!cleanup())return false;
            // Load recorded destinations before retiring the event. Unloaded wanderers have a persisted ownership hook.
            for(int n=0;n<16&&actorIndex<actors.size();n++){
                var actor=WorldTransfer.read(actors.get(actorIndex));BlockPos p=BlockPos.containing(actor.getDouble("X"),actor.getDouble("Y"),actor.getDouble("Z"));
                if(!WorldEntityTransfer.loaded(pocket,p))return false;actorIndex++;
            }
            if(actorIndex<actors.size())return false;
            for(int n=0;n<16&&chunkIndex<entityChunks.size();n++){
                if(!WorldEntityTransfer.loaded(pocket,entityChunks.get(chunkIndex)))return false;chunkIndex++;
            }
            if(chunkIndex<entityChunks.size())return false;
            int returned=0;
            for(ServerLevel level:source.getServer().getAllLevels()){
                List<Entity> loaded=new ArrayList<>();level.getAllEntities().forEach(loaded::add);
                for(Entity e:loaded){
                    if(e.getPersistentData().contains(WorldService.ANCHOR)&&e.getPersistentData().getInt(WorldService.ANCHOR)==room.slot())WorldService.restoreAnchor(e);
                    if(e.getPersistentData().contains(WorldEntityTransfer.OWNER)&&e.getPersistentData().getInt(WorldEntityTransfer.OWNER)==room.slot()){
                        returnOwned(e);if(++returned>=32)return false;
                    }
                }
            }
            for(ServerPlayer p:List.copyOf(pocket.players()))if(nearRegion(rooms,room.slot(),p.position()))WorldService.leave(p,room.slot());
            for(ServerLevel level:List.of(source,pocket)){
                List<Entity> loaded=new ArrayList<>();level.getAllEntities().forEach(loaded::add);
                for(Entity e:loaded)if(e instanceof WorldGateEntity gate&&gate.slot()==room.slot())e.discard();
            }
            BlockPos pad=WorldIsland.landing(pocket,room.slot());
            for(int x=-3;x<=3;x++)for(int z=-3;z<=3;z++){BlockPos p=pad.offset(x,-1,z);if(pocket.getBlockState(p).is(Blocks.OBSIDIAN))WorldTransfer.put(pocket,p,Blocks.AIR.defaultBlockState(),null);}
            source.save(null,true,false);pocket.save(null,true,false);
            DiscUsageData.get(source).consumeOnce(request.getUUID("Disc"),request.getUUID("Operation"));
            rooms.finishRecall(room.slot());source.getServer().overworld().getDataStorage().save();source.getServer().getPlayerList().saveAll();
            for(ServerPlayer p:source.getServer().getPlayerList().getPlayers()){
                for(int i=0;i<p.getInventory().getContainerSize();i++)NegativeMusicDiscItem.synchronize(p.getInventory().getItem(i),source);
            }
            visual(60);return true;
        }
        void evacuateSource(){
            Vec3 origin=new Vec3(room.x(),room.y(),room.z());var parent=rooms.room(rooms.primary(room.slot()));
            Vec3 end=parent==null?origin:new Vec3(parent.x(),parent.y(),parent.z());
            for(ServerPlayer p:List.copyOf(source.players())){
                if(p.isSpectator()||(p.distanceToSqr(origin)>68*68&&distanceToPath(p.position(),origin,end)>16))continue;
                Vec3 away=new Vec3(origin.x-end.x,0,origin.z-end.z);
                if(away.lengthSqr()<.01)away=new Vec3(p.getX()-origin.x,0,p.getZ()-origin.z);
                if(away.lengthSqr()<.01)away=new Vec3(1,0,0);
                WorldService.returnPlayer(p,source,BlockPos.containing(origin.add(away.normalize().scale(88))));
            }
        }
        boolean cleanup() throws IOException {
            if(cleanupRegion>=cleanupCenters.size())return true;
            Path file=dir.resolve(String.format(Locale.ROOT,"cleanup-%08d.nbt",cleanupSequence));CompoundTag batch;
            if(Files.exists(file))batch=WorldTransfer.read(file);
            else{
                int region=cleanupRegion,cursor=cleanupCursor,scanned=0;ListTag cells=new ListTag();
                while(region<cleanupCenters.size()&&scanned++<WorldRules.SCAN_BUDGET&&cells.size()<WorldRules.MOVE_BUDGET){
                    boolean main=region==0;int size=main?WorldRules.sphere().length:4096;
                    if(cursor>=size){region++;cursor=0;continue;}
                    BlockPos center=cleanupCenters.get(region),from;
                    if(main){int packed=WorldRules.sphere()[cursor++];from=center.offset(WorldRules.x(packed),WorldRules.y(packed),WorldRules.z(packed));}
                    else {int p=cursor++;from=center.offset((p&15)-8,((p>>4)&15)-8,((p>>8)&15)-8);}
                    if(pocket.getBlockState(from).isAir())continue;
                    Vec3 original=rooms.originalPosition(room.slot(),Vec3.atCenterOf(from));if(original==null)continue;
                    BlockPos to=BlockPos.containing(original);if(source.isOutsideBuildHeight(to))continue;
                    cells.add(WorldCells.capture(pocket,from,to));
                }
                batch=new CompoundTag();batch.putInt("Region",region);batch.putInt("Cursor",cursor);batch.put("Cells",cells);WorldTransfer.write(file,batch);
            }
            WorldCells.apply(pocket,source,batch);cleanupRegion=batch.getInt("Region");cleanupCursor=batch.getInt("Cursor");cleanupSequence++;
            return cleanupRegion>=cleanupCenters.size();
        }
        void visual(int progress){
            BlockPos pos=BlockPos.containing(room.x(),room.y(),room.z());
            for(ServerPlayer p:source.players())if(p.distanceToSqr(Vec3.atCenterOf(pos))<256*256)
                net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(p,new RewindVisualPacket(pos,progress,List.of(),64));
        }
    }
    private WorldRecall(){}
}
