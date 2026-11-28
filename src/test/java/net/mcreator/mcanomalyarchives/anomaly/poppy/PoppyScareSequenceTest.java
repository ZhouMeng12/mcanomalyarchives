package net.mcreator.mcanomalyarchives.anomaly.poppy;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PoppyScareSequenceTest {
    @Test void theTwoShotsPlayInOrderBeforeTheExistingLethalThreshold() {
        assertEquals(PoppyScareSequence.Stage.NONE,PoppyScareSequence.stage(PoppyAddictionRules.scare(2160)));
        assertEquals(PoppyScareSequence.Stage.MOUTH,PoppyScareSequence.stage(PoppyAddictionRules.scare(2161)));
        assertEquals(PoppyScareSequence.Stage.MOUTH,PoppyScareSequence.stage(PoppyAddictionRules.scare(2165)));
        assertEquals(PoppyScareSequence.Stage.WARNINGS,PoppyScareSequence.stage(PoppyAddictionRules.scare(2166)));
        assertEquals(PoppyScareSequence.Stage.WARNINGS,PoppyScareSequence.stage(PoppyAddictionRules.scare(2199)));
        assertFalse(PoppyAddictionRules.lethal(2199));
        assertTrue(PoppyAddictionRules.lethal(2200));
    }
    @Test void cardsAccumulateInReferenceOrderWithoutScaling() {
        assertEquals(0,PoppyScareSequence.visibleCards(2/35f).size());
        assertEquals(1,PoppyScareSequence.visibleCards(3/35f).size());
        assertEquals(2,PoppyScareSequence.visibleCards(4/35f).size());
        assertEquals(4,PoppyScareSequence.visibleCards(6/35f).size());
        assertEquals(6,PoppyScareSequence.visibleCards(10/35f).size());
        assertEquals(new PoppyScareSequence.Card(408,226,204),PoppyScareSequence.visibleCards(1).getFirst());
        assertEquals(PoppyScareSequence.visibleCards(10/35f),PoppyScareSequence.visibleCards(1));
    }
}
