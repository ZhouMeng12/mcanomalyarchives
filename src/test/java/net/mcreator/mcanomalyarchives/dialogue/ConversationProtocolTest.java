package net.mcreator.mcanomalyarchives.dialogue;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import io.netty.buffer.Unpooled;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.mcreator.mcanomalyarchives.network.*;

class ConversationProtocolTest {
    @Test void duplicateAdvanceCannotConsumeTheNextNode(){
        var turn=new DialogueTurn();int first=turn.show(DialogueTurn.Kind.LINE,0);
        assertTrue(turn.accept(first,-1));assertFalse(turn.accept(first,-1));
        int second=turn.show(DialogueTurn.Kind.LINE,0);
        assertFalse(turn.accept(first,-1));assertTrue(turn.accept(second,-1));
    }
    @Test void invalidChoicesDoNotConsumeAValidAnswer(){
        var turn=new DialogueTurn();int revision=turn.show(DialogueTurn.Kind.CHOICE,3);
        assertFalse(turn.accept(revision,-1));assertFalse(turn.accept(revision,3));
        assertFalse(turn.accept(revision-1,0));assertTrue(turn.accept(revision,2));
        assertFalse(turn.accept(revision,1));
    }
    @Test void waitingAndClosedTurnsCannotBeAdvanced(){
        var turn=new DialogueTurn();int revision=turn.show(DialogueTurn.Kind.WAIT,0);
        assertFalse(turn.accept(revision,-1));turn.show(DialogueTurn.Kind.LINE,0);turn.close();
        assertFalse(turn.accept(turn.revision(),-1));
    }
    @Test void choosingOnALineDoesNotSkipIt(){
        var turn=new DialogueTurn();int revision=turn.show(DialogueTurn.Kind.LINE,0);
        assertFalse(turn.accept(revision,0));assertTrue(turn.accept(revision,-1));
    }
    @Test void frameRoundTripsSessionRevisionAndPrivateChoices(){
        var buffer=new RegistryFriendlyByteBuf(Unpooled.buffer(),RegistryAccess.EMPTY);
        try {
            var frame=new DialogueFramePacket(UUID.randomUUID(),7,42,2,"斯万","想听哪件？","","hash",List.of("伪云","怪树"));
            DialogueFramePacket.STREAM_CODEC.encode(buffer,frame);
            assertEquals(frame,DialogueFramePacket.STREAM_CODEC.decode(buffer));
            assertEquals(0,buffer.readableBytes());
        }finally{buffer.release();}
    }
    @Test void inputRoundTripsCancellationAndIdentity(){
        var buffer=new RegistryFriendlyByteBuf(Unpooled.buffer(),RegistryAccess.EMPTY);
        try {
            var input=new DialogueInputPacket(UUID.randomUUID(),9,-1,true);
            DialogueInputPacket.STREAM_CODEC.encode(buffer,input);
            assertEquals(input,DialogueInputPacket.STREAM_CODEC.decode(buffer));
        }finally{buffer.release();}
    }
    @Test void oversizedOptionArrayIsRejectedBeforeAllocation(){
        var buffer=new RegistryFriendlyByteBuf(Unpooled.buffer(),RegistryAccess.EMPTY);
        try {
            buffer.writeUUID(UUID.randomUUID());buffer.writeInt(1);buffer.writeInt(42);buffer.writeByte(2);
            for(int i=0;i<4;i++)buffer.writeUtf("");buffer.writeVarInt(Integer.MAX_VALUE);
            assertThrows(IllegalArgumentException.class,()->DialogueFramePacket.STREAM_CODEC.decode(buffer));
        }finally{buffer.release();}
    }
}
