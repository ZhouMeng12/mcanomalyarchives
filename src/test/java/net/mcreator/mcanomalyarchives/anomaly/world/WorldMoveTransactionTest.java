package net.mcreator.mcanomalyarchives.anomaly.world;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
class WorldMoveTransactionTest {
    static class Cell implements WorldMoveTransaction.Cell {
        String source="chest:diamonds=64",target=null,snapshot=source;
        int erasures,copies;boolean failCopy,failErase;
        public boolean sourceMatches(){return snapshot.equals(source);}
        public boolean sourceEmpty(){return source==null;}
        public boolean targetMatches(){return snapshot.equals(target);}
        public boolean targetEmpty(){return target==null;}
        public void copy(){copies++;if(failCopy)throw new IllegalStateException("disk failure");target=snapshot;}
        public void erase(){erasures++;if(failErase)throw new IllegalStateException("interrupted source removal");source=null;}
    }
    @Test void copyBeforeErasePreservesContents(){var c=new Cell();assertTrue(WorldMoveTransaction.apply(c));assertNull(c.source);assertEquals(c.snapshot,c.target);assertEquals(1,c.erasures);}
    @Test void failedCopyCannotEraseOriginal(){var c=new Cell();c.failCopy=true;assertThrows(IllegalStateException.class,()->WorldMoveTransaction.apply(c));assertEquals(c.snapshot,c.source);assertEquals(0,c.erasures);c.failCopy=false;assertTrue(WorldMoveTransaction.apply(c));}
    @Test void interruptedRemovalRetriesWithoutDuplicatingCopy(){var c=new Cell();c.failErase=true;assertThrows(IllegalStateException.class,()->WorldMoveTransaction.apply(c));assertEquals(c.snapshot,c.source);assertEquals(c.snapshot,c.target);c.failErase=false;assertTrue(WorldMoveTransaction.apply(c));assertEquals(1,c.copies);}
    @Test void sourceSavedButDestinationLostRecoversFromJournal(){var c=new Cell();c.source=null;assertTrue(WorldMoveTransaction.apply(c));assertEquals(c.snapshot,c.target);assertEquals(0,c.erasures);}
    @Test void alreadyTransferredMachineIsNotResetOnReplay(){var c=new Cell();c.source=null;c.target="furnace:smelted=7";assertTrue(WorldMoveTransaction.apply(c));assertEquals("furnace:smelted=7",c.target);assertEquals(0,c.copies);}
    @Test void occupiedDestinationNeverOverwritesEitherSide(){var c=new Cell();c.target="other players chest";assertFalse(WorldMoveTransaction.apply(c));assertEquals(c.snapshot,c.source);assertEquals("other players chest",c.target);assertEquals(0,c.erasures);}
    @Test void changedOriginalPausesInsteadOfDeletingNewContents(){var c=new Cell();c.source="chest:new_contents";assertFalse(WorldMoveTransaction.apply(c));assertEquals("chest:new_contents",c.source);assertNull(c.target);}
    @Test void silentlyFailedCopyCannotEraseOriginal(){var c=new Cell(){public void copy(){}};assertFalse(WorldMoveTransaction.apply(c));assertEquals(c.snapshot,c.source);assertEquals(0,c.erasures);}
}
