package net.mcreator.mcanomalyarchives.anomaly.world;

import java.io.IOException;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;

/** Coordinate-addressed batches shared by moving portals and reverse transfers. */
final class WorldCells {
    static CompoundTag capture(ServerLevel level,BlockPos from,BlockPos to){
        CompoundTag n=new CompoundTag();n.putLong("From",from.asLong());n.putLong("To",to.asLong());n.put("State",NbtUtils.writeBlockState(level.getBlockState(from)));
        var tile=level.getBlockEntity(from);if(tile!=null)n.put("BlockEntity",tile.saveWithFullMetadata(level.registryAccess()));
        var ticks=WorldSchedules.capture(level,level.getChunkAt(from)).get(from);if(ticks!=null)n.put("Ticks",ticks);return n;
    }
    static void apply(ServerLevel source,ServerLevel target,CompoundTag batch) throws IOException {
        var cells=batch.getList("Cells",Tag.TAG_COMPOUND);
        for(int i=0;i<cells.size();i++){
            var n=cells.getCompound(i);BlockPos from=BlockPos.of(n.getLong("From")),to=BlockPos.of(n.getLong("To"));
            var state=NbtUtils.readBlockState(source.holderLookup(Registries.BLOCK),n.getCompound("State"));var be=n.contains("BlockEntity")?n.getCompound("BlockEntity"):null;
            boolean ok=WorldMoveTransaction.apply(new WorldMoveTransaction.Cell(){
                public boolean sourceEmpty(){return source.getBlockState(from).isAir();}
                public boolean targetEmpty(){return target.getBlockState(to).isAir();}
                public boolean sourceMatches(){return WorldTransfer.matches(source,from,state,be);}
                public boolean targetMatches(){return WorldTransfer.matches(target,to,state,be);}
                public void copy(){WorldTransfer.put(target,to,state,be);}
                public void erase(){WorldTransfer.put(source,from,Blocks.AIR.defaultBlockState(),null);WorldSchedules.remove(source,from);}
            });
            if(ok&&n.contains("Ticks"))WorldSchedules.resume(target,to,n.getList("Ticks",Tag.TAG_COMPOUND));
            if(!ok)throw new IOException("Transfer conflict; both copies retained: "+from+" -> "+to);
        }
    }
    private WorldCells(){}
}
