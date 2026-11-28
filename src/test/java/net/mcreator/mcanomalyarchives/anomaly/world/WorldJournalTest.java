package net.mcreator.mcanomalyarchives.anomaly.world;
import static org.junit.jupiter.api.Assertions.*;
import java.nio.file.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
class WorldJournalTest {
    @TempDir Path directory;
    @Test void compressedJournalRetainsNestedContainerDataAndReplacementIsReadable() throws Exception {
        CompoundTag n=new CompoundTag();n.putString("id","minecraft:chest");n.putString("CustomName","Treasures");n.putInt("x",-15);n.putInt("y",64);n.putInt("z",24);
        ListTag items=new ListTag();CompoundTag stack=new CompoundTag();stack.putString("id","minecraft:diamond");stack.putInt("count",64);items.add(stack);n.put("Items",items);
        CompoundTag relocated=WorldTransfer.relocate(n,new BlockPos(1024,128,-64));
        assertEquals(-15,n.getInt("x"));assertEquals(1024,relocated.getInt("x"));assertEquals(items,relocated.get("Items"));assertEquals("Treasures",relocated.getString("CustomName"));
        Path p=directory.resolve("blocks-000001.nbt");WorldTransfer.write(p,relocated);assertEquals(relocated,WorldTransfer.read(p));assertFalse(Files.exists(directory.resolve("blocks-000001.nbt.tmp")));
        relocated.putInt("Next",1536);WorldTransfer.write(p,relocated);assertEquals(relocated,WorldTransfer.read(p));
    }
    @Test void oldRoomsKeepTheirLegacyRadiusAndNewRoomsKeep64(){
        var rooms=new WorldRooms();int slot=rooms.allocate("minecraft:overworld",0,64,0,0);
        CompoundTag data=rooms.save(new CompoundTag(),null);assertEquals(64,WorldRooms.load(data,null).room(slot).radius());
        data.getList("Rooms",Tag.TAG_COMPOUND).getCompound(0).remove("Radius");assertEquals(16,WorldRooms.load(data,null).room(slot).radius());
    }
}
