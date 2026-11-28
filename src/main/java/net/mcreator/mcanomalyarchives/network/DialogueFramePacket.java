package net.mcreator.mcanomalyarchives.network;

import java.util.*;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Modes: end, line, choice, bubble, reveal bubble, clear bubble, scripted wait. */
public record DialogueFramePacket(UUID session, int revision, int actor, int mode, String speaker,
        String text, String image, String readKey, List<String> options) implements CustomPacketPayload {
    public static final Type<DialogueFramePacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("mcanomalyarchives", "dialogue_frame"));
    public static final StreamCodec<RegistryFriendlyByteBuf, DialogueFramePacket> STREAM_CODEC = StreamCodec.of((b,p) -> {
        b.writeUUID(p.session); b.writeInt(p.revision); b.writeInt(p.actor); b.writeByte(p.mode);
        b.writeUtf(p.speaker,256); b.writeUtf(p.text,8192); b.writeUtf(p.image,512); b.writeUtf(p.readKey,256);
        b.writeVarInt(p.options.size()); for (String option : p.options) b.writeUtf(option,1024);
    }, b -> {
        UUID session=b.readUUID(); int revision=b.readInt(), actor=b.readInt(), mode=b.readUnsignedByte();
        String speaker=b.readUtf(256), text=b.readUtf(8192), image=b.readUtf(512), key=b.readUtf(256);
        int count=b.readVarInt(); if(count<0 || count>16)throw new IllegalArgumentException("Invalid dialogue option count");
        List<String> options=new ArrayList<>(); for(int i=0;i<count;i++) options.add(b.readUtf(1024));
        return new DialogueFramePacket(session,revision,actor,mode,speaker,text,image,key,List.copyOf(options));
    });
    @Override public Type<DialogueFramePacket> type(){return TYPE;}
    public static void handle(DialogueFramePacket p, IPayloadContext c){
        c.enqueueWork(()->net.mcreator.mcanomalyarchives.client.dialogue.ConversationScreen.receive(p));
    }
}
