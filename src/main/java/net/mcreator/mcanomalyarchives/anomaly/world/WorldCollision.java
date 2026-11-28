package net.mcreator.mcanomalyarchives.anomaly.world;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.*;
import net.mcreator.mcanomalyarchives.network.*;
import net.neoforged.neoforge.network.PacketDistributor;

/** Real terrain collision. Disjoint staging makes overlapping translations and their undo replay-safe. */
public final class WorldCollision {
    private record Region(BlockPos home,BlockPos stage,boolean main){}
    private final ServerLevel exterior,pocket;
    private final WorldGateEntity gate;
    private final WorldRooms rooms;
    private final Path dir;
    private final List<Region> regions=new ArrayList<>();
    private final List<WorldCollisionPacket.Sample> samples=new ArrayList<>();
    private final Map<Long,BitSet> occupied=new HashMap<>();
    private final Map<Long,BlockPos> supports=new HashMap<>();
    private final Set<Long> wantedSupports=new HashSet<>();
    private final Set<String> sent=new HashSet<>();
    private final ArrayDeque<Path> replay=new ArrayDeque<>();
    private List<Path> loads=List.of();
    private ListTag actors;
    private BlockPos destination,anchor;
    private int phase,age,region,cursor,sequence,landIndex,previewColumn;
    private boolean initialized,previewReady;
    static final String EVACUATED="WorldCollisionEvacuated";

    static boolean mayBegin(ServerLevel level,int slot){
        var rooms=WorldRooms.get(level.getServer());return rooms.all().stream().noneMatch(r->r.slot()!=slot&&rooms.primary(r.slot())==rooms.primary(slot)&&rooms.collisionActive(r.slot()));
    }
    public static boolean frozen(Level level,BlockPos pos){
        if(!(level instanceof ServerLevel server)||!server.dimension().equals(WorldService.DIMENSION)||WorldTransfer.writing())return false;
        var rooms=WorldRooms.get(server.getServer());return rooms.all().stream().anyMatch(r->rooms.collisionZone(r.slot(),pos));
    }
    public static boolean held(Entity entity){
        return !(entity instanceof ServerPlayer)&&entity.level() instanceof ServerLevel level&&entity.getPersistentData().contains(EVACUATED)
            &&WorldRooms.get(level.getServer()).collisionActive(entity.getPersistentData().getInt(EVACUATED));
    }
    WorldCollision(ServerLevel level,WorldGateEntity gate) throws IOException {
        exterior=level;this.gate=gate;pocket=level.getServer().getLevel(WorldService.DIMENSION);rooms=WorldRooms.get(level.getServer());dir=WorldRecall.directory(level.getServer(),gate.slot());
        Path plan=dir.resolve("collision-plan.nbt");
        if(Files.exists(plan))readPlan(WorldTransfer.read(plan));
        else{
            chooseDestination();rooms.startCollision(gate.slot(),destination);rooms.stopCollision(gate.slot());var homes=new ArrayList<>(rooms.regions(gate.slot()));BlockPos main=rooms.center(gate.slot());homes.remove(main);homes.sort(Comparator.comparingLong(BlockPos::asLong));homes.addFirst(main);
            for(int i=0;i<homes.size();i++){
                BlockPos buffer=rooms.collisionBuffer(gate.slot(),i==0?0:1+(i-1)/16);
                if(i>0)buffer=buffer.offset(((i-1)%4)*32-48,0,(((i-1)/4)%4)*32-48);
                regions.add(new Region(homes.get(i),buffer,i==0));
            }
            rooms.startCollision(gate.slot(),destination);rooms.stopCollision(gate.slot());level.save(null,true,false);pocket.save(null,true,false);level.getServer().overworld().getDataStorage().save();WorldTransfer.write(plan,planTag());
        }
        if(Files.exists(dir.resolve("collision-complete.nbt"))){phase=5;return;}
        if(Files.exists(dir.resolve("collision-landed.nbt")))phase=4;
        else if(Files.exists(dir.resolve("collision-loaded.nbt")))phase=2;
        if(phase>=2)loads=files("collision-load-");
        else replay.addAll(files("collision-load-"));
        if(Files.exists(dir.resolve("collision-actors.nbt"))){actors=WorldTransfer.read(dir.resolve("collision-actors.nbt")).getList("Actors",Tag.TAG_COMPOUND);indexSupports();}
    }
    private List<Path> files(String prefix) throws IOException {try(var paths=Files.list(dir)){return paths.filter(p->p.getFileName().toString().startsWith(prefix)&&p.toString().endsWith(".nbt")).sorted().toList();}}
    private void chooseDestination(){
        var existing=rooms.all().stream().filter(r->r.slot()!=gate.slot()&&rooms.primary(r.slot())==rooms.primary(gate.slot())&&rooms.joined(r.slot())&&!rooms.recalled(r.slot())).sorted(Comparator.comparingDouble(r->rooms.terrainCenter(r.slot()).distSqr(rooms.center(gate.slot())))).toList();
        for(var old:existing){
            BlockPos center=rooms.terrainCenter(old.slot());List<BlockPos> directions=new ArrayList<>(List.of(new BlockPos(1,0,0),new BlockPos(-1,0,0),new BlockPos(0,0,1),new BlockPos(0,0,-1)));
            directions.sort(Comparator.comparingDouble(d->center.offset(d.multiply(WorldCollisionRules.SEPARATION)).distSqr(rooms.center(gate.slot()))));
            for(BlockPos direction:directions){
                BlockPos candidate=center.offset(direction.multiply(WorldCollisionRules.SEPARATION));
                boolean blocked=existing.stream().anyMatch(other->other.slot()!=old.slot()&&rooms.terrainCenter(other.slot()).distSqr(candidate)<112*112);
                blocked|=rooms.all().stream().filter(other->other.slot()!=gate.slot()&&!rooms.joined(other.slot())&&!rooms.recalled(other.slot())).flatMap(other->rooms.regions(other.slot()).stream()).anyMatch(p->Math.abs(p.getX()-candidate.getX())<162&&Math.abs(p.getZ()-candidate.getZ())<162);
                BlockPos observation=rooms.center(rooms.primary(gate.slot())).offset(0,0,-72);
                blocked|=Math.abs(observation.getX()-candidate.getX())<=104&&Math.abs(observation.getZ()-candidate.getZ())<=104;
                if(!blocked){anchor=center;destination=candidate;return;}
            }
        }
        throw new IllegalStateException("No collision frontier available");
    }
    private CompoundTag planTag(){
        CompoundTag n=new CompoundTag();n.putLong("Destination",destination.asLong());n.putLong("Anchor",anchor.asLong());ListTag list=new ListTag();
        for(var r:regions){var t=new CompoundTag();t.putLong("Home",r.home.asLong());t.putLong("Stage",r.stage.asLong());t.putBoolean("Main",r.main);list.add(t);}n.put("Regions",list);return n;
    }
    private void readPlan(CompoundTag n){destination=BlockPos.of(n.getLong("Destination"));anchor=BlockPos.of(n.getLong("Anchor"));var list=n.getList("Regions",Tag.TAG_COMPOUND);for(int i=0;i<list.size();i++){var r=list.getCompound(i);regions.add(new Region(BlockPos.of(r.getLong("Home")),BlockPos.of(r.getLong("Stage")),r.getBoolean("Main")));}}
    boolean advance() throws IOException {
        try{return advanceSafely();}catch(IOException|RuntimeException failure){occupied.clear();throw failure;}
    }
    private boolean advanceSafely() throws IOException {
        if(phase==5)return true;
        if(!initialized){
            if(!previewReady){if(!preparePreview())return false;previewReady=true;}
            if(!prepareActors())return false;
            initialized=true;
        }
        broadcast();
        if(phase==0){
            if(age%20==0)pulse(false,.04f+age*.001f);
            if(++age<WorldCollisionRules.WARNING)return false;
            evacuateActors();rooms.startCollision(gate.slot(),destination);exterior.getServer().overworld().getDataStorage().save();phase=1;age=0;
        }
        if(phase==1){
            if(!loadBatch())return false;
            pocket.save(null,true,false);WorldTransfer.write(dir.resolve("collision-loaded.nbt"),new CompoundTag());loads=files("collision-load-");phase=2;age=0;
        }
        if(phase==2){
            if(++age<WorldCollisionRules.APPROACH)return false;
            phase=3;age=0;pulse(true,.32f);
        }
        if(phase==3){
            if(age++%40==0)pulse(false,.13f);
            if(!landBatch())return false;
            pocket.save(null,true,false);WorldTransfer.write(dir.resolve("collision-landed.nbt"),new CompoundTag());phase=4;age=0;
        }
        if(phase==4){
            // On reload the small support index is reconstructed from the durable placements.
            if(landIndex<loads.size()){indexLanding(WorldTransfer.read(dir.resolve(String.format(Locale.ROOT,"collision-land-%08d.nbt",landIndex++))));return false;}
            placeActors();
            if(++age<WorldCollisionRules.SETTLE)return false;
            rooms.stopCollision(gate.slot());pocket.save(null,true,false);exterior.getServer().overworld().getDataStorage().save();
            WorldTransfer.write(dir.resolve("collision-complete.nbt"),new CompoundTag());phase=5;broadcast();return true;
        }
        return false;
    }
    private boolean preparePreview() throws IOException {
        Path file=dir.resolve("collision-preview.nbt");
        if(Files.exists(file)){var list=WorldTransfer.read(file).getList("Samples",Tag.TAG_COMPOUND);for(int i=0;i<list.size();i++){var n=list.getCompound(i);samples.add(new WorldCollisionPacket.Sample(n.getInt("Offset"),n.getInt("State"),n.getInt("Height")));}return true;}
        BlockPos center=regions.getFirst().home;
        for(int count=0;count<24&&previewColumn<484;count++,previewColumn++){
            int x=previewColumn%22*6-64,z=previewColumn/22*6-64;if(x*x+z*z>64*64)continue;
            int low=65,high=-65;
            for(int y=-64;y<=64;y++)if(!pocket.getBlockState(center.offset(x,y,z)).isAir()){low=Math.min(low,y);high=y;}
            if(high<low)continue;
            if(high>low){var body=pocket.getBlockState(center.offset(x,low,z));samples.add(new WorldCollisionPacket.Sample(WorldRules.pack(x,low,z),Block.getId(body),high-low));}
            samples.add(new WorldCollisionPacket.Sample(WorldRules.pack(x,high,z),Block.getId(pocket.getBlockState(center.offset(x,high,z))),1));
        }
        if(previewColumn<484)return false;
        CompoundTag tag=new CompoundTag();ListTag list=new ListTag();for(var sample:samples){var n=new CompoundTag();n.putInt("Offset",sample.offset());n.putInt("State",sample.state());n.putInt("Height",sample.height());list.add(n);}tag.put("Samples",list);WorldTransfer.write(file,tag);return true;
    }
    private boolean prepareActors() throws IOException {
        boolean loaded=true;for(var r:regions){int radius=r.main?66:10;for(int x=(r.home.getX()-radius)>>4;x<=(r.home.getX()+radius)>>4;x++)for(int z=(r.home.getZ()-radius)>>4;z<=(r.home.getZ()+radius)>>4;z++)loaded&=WorldEntityTransfer.loaded(pocket,new BlockPos(x*16,128,z*16));}
        for(int x=(destination.getX()-98)>>4;x<=(destination.getX()+98)>>4;x++)for(int z=(destination.getZ()-98)>>4;z<=(destination.getZ()+98)>>4;z++)loaded&=WorldEntityTransfer.loaded(pocket,new BlockPos(x*16,128,z*16));
        loaded&=WorldEntityTransfer.loaded(pocket,WorldIsland.landing(pocket,rooms.primary(gate.slot())));
        if(!loaded)return false;
        if(actors!=null)return true;
        actors=new ListTag();for(Entity e:pocket.getAllEntities()){
            if(e instanceof WorldGateEntity)continue;int sourceRegion=regionOf(e.position());boolean incoming=sourceRegion>=0&&e.getPersistentData().getInt(WorldEntityTransfer.OWNER)==gate.slot();
            if(!incoming&&!nearDestination(e.blockPosition()))continue;
            var n=new CompoundTag();n.putUUID("UUID",e.getUUID());n.putDouble("X",e.getX());n.putDouble("Y",e.getY());n.putDouble("Z",e.getZ());n.putBoolean("Incoming",incoming);n.putInt("Region",sourceRegion);actors.add(n);
        }
        var tag=new CompoundTag();tag.put("Actors",actors);WorldTransfer.write(dir.resolve("collision-actors.nbt"),tag);indexSupports();return true;
    }
    private void indexSupports(){for(int i=0;i<actors.size();i++){var n=actors.getCompound(i);if(n.getBoolean("Incoming"))wantedSupports.add(BlockPos.containing(n.getDouble("X"),n.getDouble("Y")-.1,n.getDouble("Z")).asLong());}}
    private int regionOf(Vec3 p){for(int i=0;i<regions.size();i++){var r=regions.get(i);int radius=r.main?66:10;if(Math.abs(p.x-r.home.getX())<=radius&&Math.abs(p.y-r.home.getY())<=radius&&Math.abs(p.z-r.home.getZ())<=radius)return i;}return -1;}
    private boolean nearDestination(BlockPos p){return Math.abs(p.getX()-destination.getX())<=98&&Math.abs(p.getZ()-destination.getZ())<=98;}
    private void evacuateActors(){
        BlockPos pad=WorldIsland.landing(pocket,rooms.primary(gate.slot())).offset(0,0,2);
        for(int i=0;i<actors.size();i++){var n=actors.getCompound(i);Entity e=pocket.getEntity(n.getUUID("UUID"));if(e==null||e.isPassenger())continue;
            if((!n.getBoolean("Incoming")||e instanceof ServerPlayer)&&e.getPersistentData().getInt(EVACUATED)!=gate.slot()){
                teleport(e,Vec3.atBottomCenterOf(pad));e.getPersistentData().putInt(EVACUATED,gate.slot());
                if(e instanceof ServerPlayer p)p.getPersistentData().putInt(WorldService.ROOM,rooms.primary(gate.slot()));
            }
        }
    }
    private boolean loadBatch() throws IOException {
        if(!replay.isEmpty()){var n=WorldTransfer.read(replay.peek());WorldCells.apply(pocket,pocket,n);replay.remove();region=n.getInt("Region");cursor=n.getInt("Cursor");sequence=n.getInt("Sequence")+1;return false;}
        if(region>=regions.size())return true;
        int r=region,c=cursor,scan=0;ListTag cells=new ListTag();
        while(r<regions.size()&&scan++<WorldCollisionRules.SCAN&&cells.size()<WorldCollisionRules.MOVE){
            var part=regions.get(r);int size=part.main?WorldRules.sphere().length:4096;if(c>=size){r++;c=0;continue;}
            BlockPos offset;if(part.main){int p=WorldRules.sphere()[c++];offset=new BlockPos(WorldRules.x(p),WorldRules.y(p),WorldRules.z(p));}else{int p=c++;offset=new BlockPos((p&15)-8,((p>>4)&15)-8,((p>>8)&15)-8);}
            BlockPos from=part.home.offset(offset);if(pocket.getBlockState(from).isAir())continue;
            var n=WorldCells.capture(pocket,from,part.stage.offset(offset));n.putInt("Part",r);cells.add(n);
        }
        var batch=new CompoundTag();batch.put("Cells",cells);batch.putInt("Region",r);batch.putInt("Cursor",c);batch.putInt("Sequence",sequence);
        Path file=dir.resolve(String.format(Locale.ROOT,"collision-load-%08d.nbt",sequence));
        // Retrying an interrupted batch must use its existing write-ahead record.
        if(Files.exists(file))batch=WorldTransfer.read(file);else WorldTransfer.write(file,batch);
        WorldCells.apply(pocket,pocket,batch);region=batch.getInt("Region");cursor=batch.getInt("Cursor");sequence++;return region>=regions.size();
    }
    private BlockPos desired(int part,BlockPos home){
        int ax=Integer.signum(destination.getX()-anchor.getX()),az=Integer.signum(destination.getZ()-anchor.getZ());
        BlockPos offset=home.subtract(regions.get(part).home);
        if(part==0){
            int along=offset.getX()*ax+offset.getZ()*az,compressed=WorldCollisionRules.compress(along);
            return destination.offset(offset).offset(ax*(compressed-along),0,az*(compressed-along));
        }
        int tangent=((part-1)%17-8)*6,lift=Math.min(64,(part-1)/17*4);
        return anchor.offset(ax*56-az*tangent,16+lift,az*56+ax*tangent).offset(offset);
    }
    private BlockPos choose(BlockPos wanted){
        return WorldCollisionRules.landing(wanted,destination,(x,z,start)->{
            long key=BlockPos.asLong(x,0,z);BitSet column=occupied.computeIfAbsent(key,k->{var bits=new BitSet(256);for(int y=20;y<=239;y++)if(!pocket.getBlockState(new BlockPos(x,y,z)).isAir())bits.set(y);return bits;});return column.nextClearBit(start);
        });
    }
    private boolean landBatch() throws IOException {
        if(landIndex>=loads.size())return true;
        Path file=dir.resolve(String.format(Locale.ROOT,"collision-land-%08d.nbt",landIndex));CompoundTag batch;
        if(Files.exists(file)){batch=WorldTransfer.read(file);occupied.clear();}
        else{
            var cells=WorldTransfer.read(loads.get(landIndex)).getList("Cells",Tag.TAG_COMPOUND);ListTag land=new ListTag();
            for(int i=0;i<cells.size();i++){
                var cell=cells.getCompound(i);BlockPos stage=BlockPos.of(cell.getLong("To")),home=BlockPos.of(cell.getLong("From"));
                if(pocket.getBlockState(stage).isAir())throw new IOException("Staged collision material missing at "+stage);
                BlockPos to=choose(desired(cell.getInt("Part"),home));if(to==null)throw new IOException("Collision ridge has no free space; material remains staged");
                occupied.get(BlockPos.asLong(to.getX(),0,to.getZ())).set(to.getY());
                var n=WorldCells.capture(pocket,stage,to);n.putLong("Home",home.asLong());land.add(n);
            }
            batch=new CompoundTag();batch.put("Cells",land);WorldTransfer.write(file,batch);
        }
        WorldCells.apply(pocket,pocket,batch);indexLanding(batch);landIndex++;return landIndex>=loads.size();
    }
    private void indexLanding(CompoundTag batch){var cells=batch.getList("Cells",Tag.TAG_COMPOUND);for(int i=0;i<cells.size();i++){var n=cells.getCompound(i);if(wantedSupports.contains(n.getLong("Home")))supports.put(n.getLong("Home"),BlockPos.of(n.getLong("To")));}}
    private void placeActors(){
        for(int i=0;i<actors.size();i++){var n=actors.getCompound(i);Entity e=pocket.getEntity(n.getUUID("UUID"));if(e==null||e instanceof ServerPlayer||e.isPassenger()||e.getPersistentData().getInt("WorldCollisionLanded")==gate.slot())continue;
            BlockPos home=BlockPos.containing(n.getDouble("X"),n.getDouble("Y")-.1,n.getDouble("Z"));BlockPos support=supports.get(home.asLong());
            BlockPos near=n.getBoolean("Incoming")?(support==null?desired(n.getInt("Region"),home).above():support.above()):home.above();
            BlockPos top=pocket.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,near);
            if(top.getY()<16||top.getY()>238)top=WorldIsland.landing(pocket,rooms.primary(gate.slot())).offset(0,0,2);
            teleport(e,Vec3.atBottomCenterOf(top));e.getPersistentData().putInt("WorldCollisionLanded",gate.slot());e.getPersistentData().remove(EVACUATED);
        }
    }
    private static void teleport(Entity e,Vec3 p){if(e instanceof ServerPlayer player)player.connection.teleport(p.x,p.y,p.z,e.getYRot(),e.getXRot());else e.teleportTo(p.x,p.y,p.z);e.fallDistance=0;e.setDeltaMovement(Vec3.ZERO);}
    private void broadcast(){
        if(age%5!=0&&phase!=5)return;
        for(ServerPlayer p:exterior.getServer().getPlayerList().getPlayers()){
            boolean inside=p.serverLevel()==pocket;BlockPos to=inside?destination:gate.blockPosition();
            if(!inside&&p.serverLevel()!=exterior)continue;
            if(p.distanceToSqr(Vec3.atCenterOf(to))>512*512)continue;
            boolean first=sent.add(p.getUUID()+"/"+p.serverLevel().dimension().location());PacketDistributor.sendToPlayer(p,new WorldCollisionPacket(p.serverLevel().dimension().location(),gate.slot(),inside?regions.getFirst().home:gate.blockPosition(),to,phase,Math.min(age,99999),inside,(first||exterior.getServer().getTickCount()%40==0)?List.copyOf(samples):List.of()));
        }
    }
    private void pulse(boolean impact,float amplitude){
        for(ServerLevel level:List.of(exterior,pocket)){
            BlockPos p=level==pocket?destination:gate.blockPosition();level.playSound(null,p,impact?SoundEvents.GENERIC_EXPLODE.value():SoundEvents.BEACON_AMBIENT,SoundSource.AMBIENT,impact?10f:5f,impact?.55f:.45f);
            if(impact)level.playSound(null,p,SoundEvents.WARDEN_SONIC_BOOM,SoundSource.AMBIENT,8f,.6f);
            for(ServerPlayer player:level.players()){double d=player.distanceToSqr(Vec3.atCenterOf(p));if(d<256*256)PacketDistributor.sendToPlayer(player,new StrangeTreeQuakePacket((float)(amplitude*(1-Math.sqrt(d)/256)),impact?32:12));}
        }
    }
}
