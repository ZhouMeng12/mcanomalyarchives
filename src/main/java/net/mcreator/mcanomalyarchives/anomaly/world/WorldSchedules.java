package net.mcreator.mcanomalyarchives.anomaly.world;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.ticks.*;

/** Deferred fluid/redstone updates travel with the blocks and resume once the scene is assembled. */
final class WorldSchedules {
    private WorldSchedules(){}
    static Map<BlockPos,ListTag> capture(ServerLevel level,LevelChunk chunk){
        Map<BlockPos,ListTag> result=new HashMap<>();
        ((LevelChunkTicks<Block>)chunk.getBlockTicks()).getAll().forEach(t->add(result,t,BuiltInRegistries.BLOCK.getKey(t.type()).toString(),false,level.getGameTime()));
        ((LevelChunkTicks<Fluid>)chunk.getFluidTicks()).getAll().forEach(t->add(result,t,BuiltInRegistries.FLUID.getKey(t.type()).toString(),true,level.getGameTime()));
        return result;
    }
    private static void add(Map<BlockPos,ListTag> map,ScheduledTick<?> tick,String id,boolean fluid,long now){
        CompoundTag n=new CompoundTag();n.putString("Type",id);n.putBoolean("Fluid",fluid);n.putLong("Delay",Math.max(1,tick.triggerTick()-now));n.putInt("Priority",tick.priority().getValue());
        map.computeIfAbsent(tick.pos(),p->new ListTag()).add(n);
    }
    static void remove(ServerLevel level,BlockPos pos){
        var chunk=level.getChunkAt(pos);
        ((LevelChunkTicks<Block>)chunk.getBlockTicks()).removeIf(t->t.pos().equals(pos));
        ((LevelChunkTicks<Fluid>)chunk.getFluidTicks()).removeIf(t->t.pos().equals(pos));
    }
    static void resume(ServerLevel level,BlockPos pos,ListTag ticks){
        level.getChunkAt(pos);
        for(int i=0;i<ticks.size();i++){
            CompoundTag t=ticks.getCompound(i);ResourceLocation id=ResourceLocation.parse(t.getString("Type"));
            long when=level.getGameTime()+Math.max(1,t.getLong("Delay"));TickPriority priority=TickPriority.byValue(t.getInt("Priority"));
            if(t.getBoolean("Fluid"))level.getFluidTicks().schedule(new ScheduledTick<>(BuiltInRegistries.FLUID.get(id),pos,when,priority,level.nextSubTickCount()));
            else level.getBlockTicks().schedule(new ScheduledTick<>(BuiltInRegistries.BLOCK.get(id),pos,when,priority,level.nextSubTickCount()));
        }
    }
}
