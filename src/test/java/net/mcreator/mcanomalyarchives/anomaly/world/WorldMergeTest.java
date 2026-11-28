package net.mcreator.mcanomalyarchives.anomaly.world;
import static org.junit.jupiter.api.Assertions.*;
import net.minecraft.nbt.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
class WorldMergeTest {
    private int add(WorldRooms r,String dim){int id=r.allocate(dim,100,64,200,0);r.complete(id);return id;}
    @Test void sameDimensionSharesOnePrimaryButNetherHasItsOwn(){
        var r=new WorldRooms();int a=add(r,"minecraft:overworld"),b=add(r,"minecraft:overworld"),c=add(r,"minecraft:the_nether");
        assertEquals(a,r.primary(b));assertEquals(c,r.primary(c));assertFalse(r.joined(b));assertTrue(r.joined(a));
        assertNotEquals(r.center(a),r.center(b));assertTrue(r.center(a).distSqr(r.center(b))>=160*160);
        assertTrue(Math.abs(r.center(a).getX()-r.center(c).getX())>=32768);
    }
    @Test void mergeUnlocksNewTerrainAndRecallRetainsTheOlderWorld(){
        var r=new WorldRooms();int first=add(r,"minecraft:overworld"),second=add(r,"minecraft:overworld");BlockPos p=r.center(second);
        assertFalse(r.contains(first,p.getX(),128,p.getZ()));assertTrue(r.busy("minecraft:overworld"));
        r.merge(second);assertTrue(r.contains(first,p.getX(),128,p.getZ()));assertFalse(r.busy("minecraft:overworld"));
        r.recall(second);assertTrue(r.busy("minecraft:overworld"));r.finishRecall(second);
        assertFalse(r.recalled(first));assertTrue(r.room(first).ready());assertEquals(first,r.latest("minecraft:overworld").slot());
        assertFalse(r.contains(first,p.getX(),128,p.getZ()));assertFalse(r.busy("minecraft:overworld"));
    }
    @Test void annexesKeepLocalGeometryAndNeverOverwriteTheMainRegion(){
        var r=new WorldRooms();int first=add(r,"minecraft:overworld"),second=add(r,"minecraft:overworld");
        BlockPos a=r.routeDestination(second,new BlockPos(15,63,-1)),b=r.routeDestination(second,new BlockPos(14,63,-1));
        assertEquals(new Vec3(15.5,63.5,-.5),r.originalPosition(second,Vec3.atCenterOf(a)));
        assertEquals(a.west(),b);assertEquals(a,r.routeDestination(second,new BlockPos(15,63,-1)));
        BlockPos next=r.routeDestination(second,new BlockPos(16,63,-1));assertTrue(a.distSqr(next)>100*100);
        for(BlockPos p:r.regions(second))assertTrue(p.distSqr(r.center(first))>=160*160);
        var copy=WorldRooms.load(r.save(new CompoundTag(),null),null);
        assertEquals(a,copy.routeDestination(second,new BlockPos(15,63,-1)));assertEquals(first,copy.primary(second));
    }
    @Test void mergeAndRecallStatesSurviveReloadWithoutRevivingCancelledEvents(){
        var r=new WorldRooms();int first=add(r,"minecraft:overworld"),second=add(r,"minecraft:overworld");r.merge(second);r.recall(second);
        var copy=WorldRooms.load(r.save(new CompoundTag(),null),null);assertTrue(copy.joined(second));assertTrue(copy.recalling(second));
        copy.finishRecall(second);copy=WorldRooms.load(copy.save(new CompoundTag(),null),null);
        assertTrue(copy.recalled(second));assertFalse(copy.recalling(second));assertEquals(first,copy.primary(second));
    }
    @Test void legacyRoomsKeepTheirTerrainAddressWhileSecondEntranceMustMerge(){
        var r=new WorldRooms();int first=add(r,"minecraft:overworld"),second=add(r,"minecraft:overworld");
        CompoundTag tag=r.save(new CompoundTag(),null);var list=tag.getList("Rooms",Tag.TAG_COMPOUND);
        for(int i=0;i<list.size();i++){list.getCompound(i).remove("Parent");list.getCompound(i).remove("Destination");}
        var copy=WorldRooms.load(tag,null);assertEquals(first,copy.primary(second));assertFalse(copy.joined(second));
        assertEquals(new BlockPos(WorldRules.centerX(second),128,WorldRules.centerZ(second)),copy.center(second));
    }
    @Test void fastFlightSweepsEveryBlockAndStopsExactlyAtTarget(){
        Vec3 point=new Vec3(-250,70,83),target=new Vec3(105,120,-37);int steps=0;
        while(point.distanceToSqr(target)>.000001){Vec3 next=WorldFlight.next(point,target);assertTrue(next.distanceTo(point)<=1.000001);assertTrue(next.distanceTo(target)<point.distanceTo(target));point=next;assertTrue(++steps<1000);}
        assertEquals(target,point);assertEquals(target,WorldFlight.next(target,target));
    }
    @Test void concurrentBirthsChooseTheFirstAllocationEvenBeforeItIsReady(){
        var r=new WorldRooms();int first=r.allocate("minecraft:overworld",0,64,0,0),second=r.allocate("minecraft:overworld",5,64,0,0);
        assertEquals(first,r.primary(second));assertNotEquals(r.center(first),r.center(second));
        r.complete(second);assertFalse(r.room(first).ready());assertFalse(r.joined(second));
    }
    @Test void recallSafetyDistanceUsesTheSegmentAndHandlesCoincidentPortals(){
        assertEquals(9,WorldRecall.distanceToPath(new Vec3(5,3,0),Vec3.ZERO,new Vec3(10,0,0)),.00001);
        assertEquals(25,WorldRecall.distanceToPath(new Vec3(15,0,0),Vec3.ZERO,new Vec3(10,0,0)),.00001);
        assertEquals(25,WorldRecall.distanceToPath(new Vec3(3,4,0),Vec3.ZERO,Vec3.ZERO),.00001);
    }
}
