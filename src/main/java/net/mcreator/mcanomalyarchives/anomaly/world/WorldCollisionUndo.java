package net.mcreator.mcanomalyarchives.anomaly.world;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** Reverse landing first, then extraction. Flush between stages before reusing any source address. */
final class WorldCollisionUndo {
    private final ServerLevel level;
    private final WorldRooms rooms;
    private final int slot;
    private final Path dir;
    private final List<Path> loads,lands;
    private final List<BlockPos> chunks=new ArrayList<>();
    private int preparation,index,chunkIndex;
    private boolean prepared,unlanded,done;
    WorldCollisionUndo(ServerLevel level,int slot,Path dir) throws IOException {
        this.level=level;this.slot=slot;this.dir=dir;rooms=WorldRooms.get(level.getServer());
        done=!Files.exists(dir.resolve("collision-plan.nbt"))||Files.exists(dir.resolve("collision-undone.nbt"));
        loads=files("collision-load-");lands=files("collision-land-");
        prepared=Files.exists(dir.resolve("collision-undo-prepared.nbt"));unlanded=Files.exists(dir.resolve("collision-unlanded.nbt"));
        if(!done){
            var plan=WorldTransfer.read(dir.resolve("collision-plan.nbt"));BlockPos center=BlockPos.of(plan.getLong("Destination"));
            rooms.startCollision(slot,center);
            for(int x=(center.getX()-100)>>4;x<=(center.getX()+100)>>4;x++)for(int z=(center.getZ()-100)>>4;z<=(center.getZ()+100)>>4;z++)chunks.add(new BlockPos(x*16,128,z*16));
        }
    }
    private List<Path> files(String prefix) throws IOException {try(var files=Files.list(dir)){return files.filter(p->p.getFileName().toString().startsWith(prefix)&&p.toString().endsWith(".nbt")).sorted().toList();}}
    boolean advance() throws IOException {
        if(done){rooms.undoCollision(slot);return true;}
        // Complete a possibly torn forward batch before reversing it; never duplicate its surviving source.
        if(!prepared){
            List<Path> pending=!Files.exists(dir.resolve("collision-loaded.nbt"))?loads:!Files.exists(dir.resolve("collision-landed.nbt"))?lands:List.of();
            if(preparation<pending.size()){WorldCells.apply(level,level,WorldTransfer.read(pending.get(preparation)));preparation++;return false;}
            marker("collision-undo-prepared.nbt");prepared=true;
        }
        for(int n=0;n<16&&chunkIndex<chunks.size();n++){
            if(!WorldEntityTransfer.loaded(level,chunks.get(chunkIndex)))return false;chunkIndex++;
        }
        if(chunkIndex<chunks.size())return false;
        // Keep observers out of a terrain region while it is dismantled.
        BlockPos pad=WorldIsland.landing(level,rooms.primary(slot)).offset(0,0,2);
        for(ServerPlayer player:List.copyOf(level.players()))if(rooms.collisionZone(slot,player.blockPosition())){
            player.connection.teleport(pad.getX()+.5,pad.getY(),pad.getZ()+.5,player.getYRot(),player.getXRot());player.fallDistance=0;
        }
        if(!unlanded){
            if(index<lands.size()){reverse(lands.get(lands.size()-1-index),"collision-unland-",index);index++;return false;}
            marker("collision-unlanded.nbt");unlanded=true;index=0;
        }
        if(index<loads.size()){reverse(loads.get(loads.size()-1-index),"collision-unload-",index);index++;return false;}
        restoreActors();
        // Persist terrain/actors before publishing completion; metadata can be repaired after a crash.
        marker("collision-undone.nbt");rooms.undoCollision(slot);level.getServer().overworld().getDataStorage().save();done=true;return true;
    }
    private void reverse(Path forward,String prefix,int index) throws IOException {
        Path file=dir.resolve(String.format(Locale.ROOT,prefix+"%08d.nbt",index));CompoundTag reverse;
        if(Files.exists(file))reverse=WorldTransfer.read(file);
        else {
            var cells=WorldTransfer.read(forward).getList("Cells",Tag.TAG_COMPOUND);ListTag moves=new ListTag();
            for(int i=cells.size()-1;i>=0;i--){var cell=cells.getCompound(i);BlockPos from=BlockPos.of(cell.getLong("To")),to=BlockPos.of(cell.getLong("From"));
                if(!level.getBlockState(from).isAir())moves.add(WorldCells.capture(level,from,to));
            }
            reverse=new CompoundTag();reverse.put("Cells",moves);WorldTransfer.write(file,reverse);
        }
        WorldCells.apply(level,level,reverse);
    }
    private void restoreActors() throws IOException {
        Path file=dir.resolve("collision-actors.nbt");if(!Files.exists(file))return;
        var list=WorldTransfer.read(file).getList("Actors",Tag.TAG_COMPOUND);
        for(int i=0;i<list.size();i++){
            var n=list.getCompound(i);Entity entity=level.getEntity(n.getUUID("UUID"));if(entity==null||entity instanceof ServerPlayer)continue;
            if(entity.isPassenger())continue;
            entity.teleportTo(n.getDouble("X"),n.getDouble("Y"),n.getDouble("Z"));entity.fallDistance=0;entity.setDeltaMovement(Vec3.ZERO);
            entity.getPersistentData().remove(WorldCollision.EVACUATED);entity.getPersistentData().remove("WorldCollisionLanded");
        }
    }
    private void marker(String name) throws IOException {level.save(null,true,false);WorldTransfer.write(dir.resolve(name),new CompoundTag());}
}
