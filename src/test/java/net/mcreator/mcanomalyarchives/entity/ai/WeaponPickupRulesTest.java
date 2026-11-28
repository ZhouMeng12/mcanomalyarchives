package net.mcreator.mcanomalyarchives.entity.ai;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class WeaponPickupRulesTest {
    @Test void fullInventoryRejectsEqualWorseAndUnrelatedWeapons() {
        assertEquals(-1,WeaponPickupRules.upgradeSlot(new boolean[]{true,true},new double[]{7,9},7));
        assertEquals(-1,WeaponPickupRules.upgradeSlot(new boolean[]{true,true},new double[]{7,9},3));
        assertEquals(-1,WeaponPickupRules.upgradeSlot(new boolean[]{false,false},new double[]{7,9},100));
    }
    @Test void upgradeChoosesWorstMatchingSlotWithoutMutatingInventory() {
        double[] scores={3,5,7}; boolean[] types={false,true,true};
        assertEquals(1,WeaponPickupRules.upgradeSlot(types,scores,9));
        assertArrayEquals(new double[]{3,5,7},scores);
    }
}
