package net.mcreator.mcanomalyarchives.anomaly.world;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.LevelResource;

/** Bounded spherical migration with write-ahead NBT batches. Never erase before verifying the copy. */
@net.neoforged.fml.common.EventBusSubscriber(modid="mcanomalyarchives")
public final class WorldTransfer {
    private static boolean suppressSpawns;
    public static boolean writing(){return suppressSpawns;}
    @net.neoforged.bus.api.SubscribeEvent
    public static void noTransferDrops(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent event){
        if(suppressSpawns&&!event.getLevel().isClientSide())event.setCanceled(true);
    }
    private final ServerLevel source,target;
    private final BlockPos origin,destination;
    final Path directory;
    private final ArrayDeque<Path> replay=new ArrayDeque<>();
    private CompoundTag pending;
    private final Map<BlockPos,ListTag> schedules=new LinkedHashMap<>();
    private int cursor;
    private boolean committed;
    WorldTransfer(ServerLevel source,ServerLevel target,int slot,BlockPos origin) throws IOException {
        this.source=source;this.target=target;this.origin=origin;
        destination=WorldRooms.get(source.getServer()).center(slot);
        directory=source.getServer().getWorldPath(LevelResource.ROOT).resolve("data/named-world-transfers/"+slot);
        Files.createDirectories(directory);
        committed=Files.exists(directory.resolve("committed.nbt"));
        if(committed){cursor=WorldRules.sphere().length;return;}
        try(var paths=Files.list(directory)){paths.filter(p->p.getFileName().toString().startsWith("blocks-")&&p.toString().endsWith(".nbt")).sorted().forEach(replay::add);}
    }
    boolean advance(int radius) throws IOException {
        if(committed)return true;
        if(pending==null&&!replay.isEmpty())pending=read(replay.remove());
        if(pending!=null){apply(pending);cursor=Math.max(cursor,pending.getInt("Next"));pending=null;return caughtUp(radius);}
        int[] offsets=WorldRules.sphere();int next=cursor,scanned=0;
        ListTag cells=new ListTag();
        Map<Long,Map<BlockPos,ListTag>> ticking=new HashMap<>();
        while(next<offsets.length&&WorldRules.shell(offsets[next])<=radius&&scanned++<WorldRules.SCAN_BUDGET&&cells.size()<WorldRules.MOVE_BUDGET){
            int offset=offsets[next++];BlockPos p=at(origin,offset);
            if(source.isOutsideBuildHeight(p))continue;
            BlockState state=source.getBlockState(p);if(state.isAir())continue;
            CompoundTag n=new CompoundTag();n.putInt("Offset",offset);n.put("State",NbtUtils.writeBlockState(state));
            var be=source.getBlockEntity(p);if(be!=null)n.put("BlockEntity",be.saveWithFullMetadata(source.registryAccess()));
            var ticks=ticking.computeIfAbsent(net.minecraft.world.level.ChunkPos.asLong(p),key->WorldSchedules.capture(source,source.getChunkAt(p))).get(p);
            if(ticks!=null)n.put("Ticks",ticks);
            cells.add(n);
        }
        if(next==cursor)return caughtUp(radius);
        CompoundTag batch=new CompoundTag();batch.putInt("Next",next);batch.put("Cells",cells);
        write(directory.resolve(String.format(java.util.Locale.ROOT,"blocks-%08d.nbt",next)),batch);
        pending=batch;apply(batch);cursor=next;pending=null;
        return caughtUp(radius);
    }
    private boolean caughtUp(int radius){return replay.isEmpty()&&(cursor>=WorldRules.sphere().length||WorldRules.shell(WorldRules.sphere()[cursor])>radius);}
    boolean complete(){return pending==null&&replay.isEmpty()&&cursor>=WorldRules.sphere().length;}
    boolean resumeSchedules(){
        var iterator=schedules.entrySet().iterator();int budget=WorldRules.SCAN_BUDGET;
        while(iterator.hasNext()&&budget-->0){var entry=iterator.next();WorldSchedules.resume(target,entry.getKey(),entry.getValue());iterator.remove();}
        return schedules.isEmpty();
    }
    void commit() throws IOException {
        if(committed)return;
        if(!complete())throw new IllegalStateException("Incomplete world transfer");
        target.save(null,true,false);source.save(null,true,false);
        CompoundTag marker=new CompoundTag();marker.putBoolean("Complete",true);write(directory.resolve("committed.nbt"),marker);committed=true;
    }
    private void apply(CompoundTag batch) throws IOException {
        ListTag cells=batch.getList("Cells",Tag.TAG_COMPOUND);
        for(int i=0;i<cells.size();i++){
            CompoundTag n=cells.getCompound(i);int offset=n.getInt("Offset");
            BlockPos from=at(origin,offset),to=at(destination,offset);
            BlockState state=NbtUtils.readBlockState(source.holderLookup(Registries.BLOCK),n.getCompound("State"));
            CompoundTag be=n.contains("BlockEntity")?n.getCompound("BlockEntity"):null;
            boolean moved=WorldMoveTransaction.apply(new WorldMoveTransaction.Cell(){
                public boolean sourceEmpty(){return source.getBlockState(from).isAir();}
                public boolean targetEmpty(){return target.getBlockState(to).isAir();}
                public boolean sourceMatches(){return matches(source,from,state,be);}
                public boolean targetMatches(){return matches(target,to,state,be);}
                public void copy(){put(target,to,state,be);}
                public void erase(){put(source,from,Blocks.AIR.defaultBlockState(),null);WorldSchedules.remove(source,from);}
            });
            if(moved&&n.contains("Ticks"))schedules.put(to,n.getList("Ticks",Tag.TAG_COMPOUND));
            if(!moved)throw new IOException("World transfer conflict at "+from+" -> "+to+"; original and journal retained");
        }
    }
    static CompoundTag relocate(CompoundTag n,BlockPos p){CompoundTag copy=n.copy();copy.putInt("x",p.getX());copy.putInt("y",p.getY());copy.putInt("z",p.getZ());return copy;}
    static boolean matches(ServerLevel level,BlockPos p,BlockState state,CompoundTag n){
        if(!level.getBlockState(p).equals(state))return false;
        var be=level.getBlockEntity(p);
        return n==null?be==null:be!=null&&relocate(n,p).equals(be.saveWithFullMetadata(level.registryAccess()));
    }
    static void put(ServerLevel level,BlockPos p,BlockState state,CompoundTag n){
        boolean capture=level.captureBlockSnapshots,previousSuppression=suppressSpawns;level.captureBlockSnapshots=true;suppressSpawns=true;
        try{
            level.removeBlockEntity(p);
            var chunk=level.getChunkAt(p);chunk.setBlockState(p,state,false);
            if(n!=null){
                var be=BlockEntity.loadStatic(p,state,relocate(n,p),level.registryAccess());
                if(be==null)throw new IllegalStateException("Cannot restore block entity at "+p);
                level.setBlockEntity(be);be.setChanged();
            }
            chunk.setUnsaved(true);level.getChunkSource().blockChanged(p);level.getChunkSource().getLightEngine().checkBlock(p);
        }finally{level.captureBlockSnapshots=capture;suppressSpawns=previousSuppression;}
    }
    private static BlockPos at(BlockPos center,int p){return center.offset(WorldRules.x(p),WorldRules.y(p),WorldRules.z(p));}
    static CompoundTag read(Path path) throws IOException{return NbtIo.readCompressed(path,NbtAccounter.create(64L*1024*1024));}
    static void write(Path path,CompoundTag tag) throws IOException {
        Path temporary=path.resolveSibling(path.getFileName()+".tmp");NbtIo.writeCompressed(tag,temporary);
        try(var file=java.nio.channels.FileChannel.open(temporary,StandardOpenOption.WRITE)){file.force(true);}
        try{Files.move(temporary,path,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}
        catch(AtomicMoveNotSupportedException e){Files.move(temporary,path,StandardCopyOption.REPLACE_EXISTING);}
    }
}
