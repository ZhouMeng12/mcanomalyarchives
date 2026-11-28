package net.mcreator.mcanomalyarchives.anomaly.earth;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import net.minecraft.core.BlockPos;

class EarthCraterTest {
    static class World implements EarthCrater.Terrain {
        final Set<BlockPos> cleared=new HashSet<>();final Set<Integer> visited=new HashSet<>();
        int surfaceQueries;boolean unloaded;
        public boolean loaded(int x,int z){visited.add(x);return !unloaded || x!=101;}
        public int surface(int x,int z){surfaceQueries++;return 10;}
        public int minimumY(){return -64;}
        public void clear(int x,int y,int z){cleared.add(new BlockPos(x,y,z));}
    }
    final BlockPos center=new BlockPos(100,0,200);
    final List<BlockPos> columns=List.of(BlockPos.ZERO,new BlockPos(1,0,0),new BlockPos(2,0,0));
    @Test void fullCraterExistsWhenTheSingleDetonationCallReturns(){
        var world=new World();EarthCrater.excavate(center,columns,0,world);
        assertEquals(Set.of(100,101,102),world.visited);
        assertEquals(3,world.surfaceQueries);
        for(int x=100;x<=102;x++){
            assertTrue(world.cleared.contains(new BlockPos(x,10,200)));
            assertTrue(world.cleared.contains(new BlockPos(x,-64,200)));
        }
        assertEquals(3*75,world.cleared.size());
        assertFalse(world.cleared.contains(new BlockPos(100,-65,200)));
    }
    @Test void unloadedColumnsAreNeverQueriedOrForcedIntoExistence(){
        var world=new World();world.unloaded=true;EarthCrater.excavate(center,columns,0,world);
        assertEquals(2,world.surfaceQueries);
        assertFalse(world.cleared.stream().anyMatch(p->p.getX()==101));
    }
    @Test void legacyCursorFinishesAllRemainingColumnsInOneCall(){
        var world=new World();EarthCrater.excavate(center,columns,1,world);
        assertEquals(Set.of(101,102),world.visited);assertEquals(150,world.cleared.size());
    }
    @Test void rimKeepsTheBowlProfileInsteadOfDrillingToFullDepth(){
        var world=new World();EarthCrater.excavate(center,List.of(new BlockPos(EarthRules.FINAL_RADIUS,0,0)),0,world);
        assertEquals(11,world.cleared.size());assertTrue(world.cleared.contains(new BlockPos(228,0,200)));
        assertFalse(world.cleared.contains(new BlockPos(228,-1,200)));
    }
}
