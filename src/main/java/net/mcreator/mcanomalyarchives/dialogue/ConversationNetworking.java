package net.mcreator.mcanomalyarchives.dialogue;
import net.mcreator.mcanomalyarchives.network.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
@EventBusSubscriber(modid="mcanomalyarchives")
public final class ConversationNetworking {
    @SubscribeEvent public static void register(RegisterPayloadHandlersEvent e){
        var r=e.registrar("conversation-1");
        r.playToClient(DialogueFramePacket.TYPE,DialogueFramePacket.STREAM_CODEC,DialogueFramePacket::handle);
        r.playToServer(DialogueInputPacket.TYPE,DialogueInputPacket.STREAM_CODEC,DialogueInputPacket::handle);
    }
}
