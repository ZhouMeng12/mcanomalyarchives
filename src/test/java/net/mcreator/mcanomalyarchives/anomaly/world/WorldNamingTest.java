package net.mcreator.mcanomalyarchives.anomaly.world;

import static org.junit.jupiter.api.Assertions.*;
import net.mcreator.mcanomalyarchives.anomaly.nametag.NameRules;
import org.junit.jupiter.api.Test;

class WorldNamingTest {
    @Test void worldHasItsOwnRouteAndCannotFallThroughToGarbledOrEarth(){
        for(String text:new String[]{"世界","world","WORLD","the world","「世界」"})
            assertEquals(NameRules.Special.WORLD,NameRules.special(text));
        assertEquals(NameRules.Special.EARTH,NameRules.special("地球"));
        assertEquals(NameRules.Special.ERASE,NameRules.special("无"));
    }
    @Test void requestedWordplayUsesErasureInsteadOfGarbledFallback(){
        for(String text:new String[]{"滚木","棍木","棍母","「棍母」"})
            assertEquals(NameRules.Special.ERASE,NameRules.special(text));
    }
}
