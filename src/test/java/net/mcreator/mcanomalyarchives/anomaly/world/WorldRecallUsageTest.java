package net.mcreator.mcanomalyarchives.anomaly.world;
import static org.junit.jupiter.api.Assertions.*;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.mcreator.mcanomalyarchives.anomaly.rewind.DiscUsageData;
import org.junit.jupiter.api.Test;
class WorldRecallUsageTest {
    @Test void retryingTheSameWorldUndoDoesNotWearTheDiscTwice(){
        var usage=new DiscUsageData();UUID disc=UUID.randomUUID(),operation=UUID.randomUUID();
        usage.consumeOnce(disc,operation);usage.consumeOnce(disc,operation);assertEquals(1,usage.used(disc));
        usage.consumeOnce(disc,UUID.randomUUID());assertEquals(2,usage.used(disc));
        var saved=usage.save(new CompoundTag(),null);assertEquals(2,saved.getInt(disc.toString()));assertTrue(saved.getBoolean("operation:"+operation));
        var restored=DiscUsageData.load(saved,null);restored.consumeOnce(disc,operation);assertEquals(2,restored.used(disc));
    }
}
