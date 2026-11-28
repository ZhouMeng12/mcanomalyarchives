package net.mcreator.mcanomalyarchives.anomaly.world;
import static org.junit.jupiter.api.Assertions.*;
import java.util.HashSet;
import org.junit.jupiter.api.Test;
class WorldRulesTest {
    @Test void warningGivesEightSecondsWithoutTerrainCapture(){
        assertEquals(160,WorldRules.WARNING);
        for(int t=0;t<160;t++)assertEquals(0,WorldRules.captureRadius(t));
        assertTrue(WorldRules.EXPAND>=400);
    }
    @Test void expansionReaches128BlocksThenContractsToOneBlock(){
        float last=0;
        for(int t=0;t<=WorldRules.WARNING+WorldRules.EXPAND;t++){
            float now=WorldRules.radius(t);assertTrue(now>=last);last=now;
        }
        assertEquals(128,2*last);
        for(int t=WorldRules.WARNING+WorldRules.EXPAND+WorldRules.HOLD;t<=WorldRules.FORM_TICKS;t++){
            float now=WorldRules.radius(t);assertTrue(now<=last);last=now;
        }
        assertEquals(.5f,last);assertEquals(.5f,WorldRules.radius(10000));
    }
    @Test void formationCannotPublishAnIncompleteTransfer(){
        assertFalse(WorldRules.ready(WorldRules.FORM_TICKS-1,true));
        assertFalse(WorldRules.ready(WorldRules.FORM_TICKS,false));
        assertTrue(WorldRules.ready(WorldRules.FORM_TICKS,true));
    }
    @Test void sphereHasEveryCellExactlyOnceAndNeverEscapesTheBoundary(){
        int[] offsets=WorldRules.sphere();var seen=new java.util.BitSet(1<<24);int last=0;
        for(int p:offsets){
            assertFalse(seen.get(p));seen.set(p);
            int shell=WorldRules.shell(p);assertTrue(shell>=last&&shell<=64);last=shell;
            assertTrue(WorldRules.inside(WorldRules.x(p),WorldRules.y(p),WorldRules.z(p),64));
            assertEquals(p,WorldRules.pack(WorldRules.x(p),WorldRules.y(p),WorldRules.z(p)));
        }
        int expected=0;
        for(int x=-64;x<=64;x++)for(int y=-64;y<=64;y++)for(int z=-64;z<=64;z++)if(WorldRules.inside(x,y,z,64))expected++;
        assertEquals(expected,offsets.length);assertTrue(expected>1000000);assertTrue(expected<1200000);
    }
    @Test void roomsAreSeparatedAndInvalidSlotsCannotAddressOtherRooms(){
        var centers=new HashSet<String>();
        for(int slot=0;slot<10000;slot++){
            int x=WorldRules.centerX(slot),z=WorldRules.centerZ(slot);
            assertTrue(centers.add(x+":"+z));assertFalse(WorldRules.outside(x,128,z-72,slot));
            assertTrue(WorldRules.outside(x+WorldRules.SPACING,128,z,slot));
        }
        assertThrows(IllegalArgumentException.class,()->WorldRules.centerX(-1));
        assertThrows(IllegalArgumentException.class,()->WorldRules.centerZ(10000));
    }
    @Test void sphericalCornersAreExcludedAndBothPolesIncluded(){
        assertFalse(WorldRules.inside(64,64,0,64));assertTrue(WorldRules.inside(0,-64,0,64));assertTrue(WorldRules.inside(0,64,0,64));
        assertTrue(WorldRules.outside(0,15,0,0));assertTrue(WorldRules.outside(0,241,0,0));
        assertTrue(WorldRules.outside(105,128,0,0));assertFalse(WorldRules.outside(64,192,0,0));
    }
}
