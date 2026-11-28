package net.mcreator.mcanomalyarchives.anomaly.world;

import static org.junit.jupiter.api.Assertions.*;
import net.minecraft.nbt.*;
import org.junit.jupiter.api.Test;

class WorldRoomsTest {
    @Test void interruptedBirthStaysUnreadyAcrossRealNbtRoundTrip(){
        var rooms=new WorldRooms();int slot=rooms.allocate("minecraft:overworld",-45.25,64,23.5,92);
        var copy=WorldRooms.load(rooms.save(new CompoundTag(),null),null);
        assertEquals(rooms.room(slot),copy.room(slot));assertFalse(copy.room(slot).ready());
    }
    @Test void finishedWorldAndReturnAddressSurviveWithoutAnyAnimal(){
        var rooms=new WorldRooms();int slot=rooms.allocate("minecraft:the_nether",6.5,91,-72.5,-30);rooms.complete(slot);
        var copy=WorldRooms.load(rooms.save(new CompoundTag(),null),null);
        assertEquals(rooms.room(slot),copy.room(slot));assertTrue(copy.room(slot).ready());
        assertEquals("minecraft:the_nether",copy.room(slot).dimension());
        assertEquals(-72.5,copy.room(slot).z());
    }
    @Test void allocatingAfterReloadDoesNotOverwriteFirstWorld(){
        var rooms=new WorldRooms();int a=rooms.allocate("minecraft:overworld",1,2,3,0);rooms.complete(a);
        var copy=WorldRooms.load(rooms.save(new CompoundTag(),null),null);
        int b=copy.allocate("minecraft:the_end",4,5,6,90);
        assertNotEquals(a,b);assertTrue(copy.room(a).ready());assertFalse(copy.room(b).ready());
        assertEquals(1,copy.room(a).x());assertEquals(4,copy.room(b).x());
    }
    @Test void staleAllocatorCursorIsRepairedFromSavedRooms(){
        var rooms=new WorldRooms();for(int i=0;i<4;i++)rooms.allocate("minecraft:overworld",0,64,0,0);
        var n=rooms.save(new CompoundTag(),null);n.putInt("Next",0);
        var copy=WorldRooms.load(n,null);assertEquals(4,copy.allocate("minecraft:overworld",0,64,0,0));
    }
    @Test void corruptCoordinatesAndOutOfRangeSlotsAreRejected(){
        CompoundTag root=new CompoundTag();ListTag list=new ListTag();
        CompoundTag bad=new CompoundTag();bad.putString("Dimension","minecraft:overworld");bad.putInt("Slot",12);bad.putDouble("X",Double.NaN);list.add(bad);
        CompoundTag huge=bad.copy();huge.putDouble("X",0);huge.putInt("Slot",10000);list.add(huge);root.put("Rooms",list);
        var rooms=WorldRooms.load(root,null);assertNull(rooms.room(12));assertNull(rooms.room(10000));
    }
    @Test void reachingAllocationLimitFailsInsteadOfReusingExistingRooms(){
        CompoundTag n=new CompoundTag();n.putInt("Next",10000);var rooms=WorldRooms.load(n,null);
        assertEquals(-1,rooms.allocate("minecraft:overworld",0,64,0,0));
    }
    @Test void rejectedGateAllocationIsNotRecoveredAsAnUnrequestedEvent(){
        var rooms=new WorldRooms();int slot=rooms.allocate("minecraft:overworld",0,64,0,0);rooms.abandon(slot);
        var copy=WorldRooms.load(rooms.save(new CompoundTag(),null),null);assertNull(copy.room(slot));
        assertNotEquals(slot,copy.allocate("minecraft:overworld",0,64,0,0));
    }
}
