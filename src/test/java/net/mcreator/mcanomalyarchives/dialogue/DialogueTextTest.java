package net.mcreator.mcanomalyarchives.dialogue;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class DialogueTextTest {
    @Test void chineseAndEmojiRevealWholeCharacters(){
        var t=new DialogueText("你好😀！");assertEquals(4,t.length());
        assertEquals("你好😀",t.prefix(3));assertEquals("",t.prefix(0));assertEquals("你好😀！",t.prefix(99));
    }
    @Test void accentsAndJoinedEmojiStayTogether(){
        var t=new DialogueText("e\u0301👩‍🚀好");assertEquals(3,t.length());
        assertEquals("e\u0301",t.prefix(1));assertEquals("e\u0301👩‍🚀",t.prefix(2));
    }
    @Test void formattingCodesDoNotConsumeVisibleCharacterTime(){
        var t=new DialogueText("§a你好§r！");assertEquals(3,t.length());
        assertEquals("§a你",t.prefix(1));assertEquals("§a你好§r！",t.prefix(3));
    }
    @Test void clockIsClampedAndUsesConfiguredSpeed(){
        var t=new DialogueText("一二三四五六七八九十");
        assertEquals(0,t.countAt(-500,24));assertEquals(6,t.countAt(250,24));assertEquals(10,t.countAt(10000,24));
    }
    @Test void emptyTextCompletesWithoutAnInvalidSubstring(){
        var t=new DialogueText("");assertEquals(0,t.length());assertEquals("",t.prefix(1));
    }
    @Test void speakersAndPicturesSurviveParsingAndSnapshotsAreImmutable(){
        var story=Story.parse("斯万[图:mcanomalyarchives:item/anomalycodex]: 你好！", "test");
        var node=story.nodes("start").getFirst();assertEquals("斯万",node.speaker());assertEquals("你好！",node.text());
        assertEquals("mcanomalyarchives:item/anomalycodex",node.image());
        assertThrows(UnsupportedOperationException.class,()->story.nodes("start").clear());
        assertThrows(UnsupportedOperationException.class,()->story.labels().clear());
    }
}
