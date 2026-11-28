package net.mcreator.mcanomalyarchives.anomaly.world;

import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class WorldCollisionRulesTest {
    @Test void approachStartsAndEndsAtRealRegionsAndAccelerates(){
        Vec3 a=new Vec3(160,128,0),b=new Vec3(112,128,0);
        assertEquals(a,WorldCollisionRules.trajectory(a,b,0));
        assertEquals(0,WorldCollisionRules.trajectory(a,b,1).distanceTo(b),1e-9);
        assertTrue(WorldCollisionRules.trajectory(a,b,.5f).y>128);
        assertTrue(Math.abs(WorldCollisionRules.trajectory(a,b,.75f).x-WorldCollisionRules.trajectory(a,b,.5f).x)>Math.abs(WorldCollisionRules.trajectory(a,b,.5f).x-WorldCollisionRules.trajectory(a,b,.25f).x));
    }
    @Test void compressionIsContinuousAndKeepsFrontInContactWithOlderSphere(){
        assertEquals(-56,WorldCollisionRules.compress(-64));assertEquals(48,WorldCollisionRules.compress(64));
        for(int x=-63;x<=64;x++)assertTrue(WorldCollisionRules.compress(x)>=WorldCollisionRules.compress(x-1)&&WorldCollisionRules.compress(x)-WorldCollisionRules.compress(x-1)<=1);
        assertTrue(WorldCollisionRules.SEPARATION+WorldCollisionRules.compress(-64)<WorldRules.RADIUS);
    }
    @Test void denseCollisionConservesIncomingBlocksAndNeverOverwritesOldTerrain(){
        Map<BlockPos,Integer> cells=new HashMap<>();Map<BlockPos,Integer> old=new HashMap<>();BlockPos center=new BlockPos(112,128,0);
        for(int x=56;x<65;x++)for(int z=-3;z<=3;z++)for(int y=60;y<180;y++)old.put(new BlockPos(x,y,z),-1);
        cells.putAll(old);int count=0;
        for(int x=-64;x<=-28;x++)for(int z=-3;z<=3;z++)for(int y=90;y<170;y++){
            var wanted=center.offset(WorldCollisionRules.compress(x),y-128,z);
            var target=WorldCollisionRules.landing(wanted,center,p->!cells.containsKey(p));assertNotNull(target);
            assertNull(cells.put(target,count++));
        }
        assertEquals(old.size()+count,cells.size());old.forEach((p,value)->assertEquals(value,cells.get(p)));
        assertTrue(cells.keySet().stream().anyMatch(p->p.getY()>180));
    }
    @Test void fullColumnSpillsSidewaysAndFullRegionPauses(){
        var center=new BlockPos(0,128,0);
        var target=WorldCollisionRules.landing(center,center,(x,z,y)->x==0&&z==0?240:y);
        assertNotNull(target);assertNotEquals(0,Math.max(Math.abs(target.getX()),Math.abs(target.getZ())));
        assertNull(WorldCollisionRules.landing(center,center,(x,z,y)->240));
        assertNull(WorldCollisionRules.landing(center.offset(150,0,0),center,(x,z,y)->y));
    }
    @Test void collisionReservationsFreezeAndSurviveReloadWithoutChangingBirthCoordinates(){
        var rooms=new WorldRooms();int root=rooms.allocate("minecraft:overworld",0,70,0,0);rooms.complete(root);
        int child=rooms.allocate("minecraft:overworld",200,70,0,0);BlockPos home=rooms.center(child),dest=rooms.center(root).offset(112,0,0);
        rooms.startCollision(child,dest);BlockPos staging=rooms.collisionBuffer(child,0);
        assertTrue(Math.abs(staging.getX()-dest.getX())>=160||Math.abs(staging.getZ()-dest.getZ())>=160);
        var copy=WorldRooms.load(rooms.save(new CompoundTag(),null),null);
        assertEquals(home,copy.center(child));assertEquals(dest,copy.terrainCenter(child));assertEquals(staging,copy.collisionBuffer(child,0));
        assertTrue(copy.collisionZone(child,dest));assertTrue(copy.collisionZone(child,staging));
        copy.stopCollision(child);assertFalse(copy.collisionZone(child,dest));assertEquals(dest,copy.terrainCenter(child));
        copy.undoCollision(child);assertEquals(home,copy.terrainCenter(child));assertEquals(rooms.room(root),copy.room(root));
    }
    private record Move(int from,int to,String value){}
    private static void apply(Map<Integer,String> cells,Move move,boolean failErase){
        assertTrue(WorldMoveTransaction.apply(new WorldMoveTransaction.Cell(){
            public boolean sourceEmpty(){return !cells.containsKey(move.from);}
            public boolean targetEmpty(){return !cells.containsKey(move.to);}
            public boolean sourceMatches(){return move.value.equals(cells.get(move.from));}
            public boolean targetMatches(){return move.value.equals(cells.get(move.to));}
            public void copy(){cells.put(move.to,move.value);}
            public void erase(){if(failErase)throw new IllegalStateException("crash after copying chest");cells.remove(move.from);}
        }));
    }
    @Test void overlappingTranslationAndRollbackKeepContainerContentsAcrossTornCopy(){
        Map<Integer,String> cells=new HashMap<>(Map.of(0,"old-world",1,"chest:diamonds=64",2,"machine:energy=120"));
        List<Move> extraction=List.of(new Move(1,101,cells.get(1)),new Move(2,102,cells.get(2)));
        assertThrows(IllegalStateException.class,()->apply(cells,extraction.getFirst(),true));
        for(var move:extraction)apply(cells,move,false);
        List<Move> landing=List.of(new Move(101,2,cells.get(101)),new Move(102,3,cells.get(102)));
        for(var move:landing)apply(cells,move,false);
        assertEquals(3,cells.size());assertEquals("old-world",cells.get(0));
        // Simulate taking loot after merging. Undo must return live inventory, not the old snapshot.
        cells.put(2,"chest:diamonds=7");
        for(var move:landing)apply(cells,new Move(move.to,move.from,cells.get(move.to)),false);
        for(var move:extraction)apply(cells,new Move(move.to,move.from,cells.get(move.to)),false);
        assertEquals(Map.of(0,"old-world",1,"chest:diamonds=7",2,"machine:energy=120"),cells);
    }
}
