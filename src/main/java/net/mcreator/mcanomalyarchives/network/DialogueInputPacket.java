package net.mcreator.mcanomalyarchives.network;

import java.util.UUID;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record DialogueInputPacket(UUID session,int revision,int choice,boolean cancel) implements CustomPacketPayload {
    public static final Type<DialogueInputPacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("mcanomalyarchives","dialogue_input"));
    public static final StreamCodec<RegistryFriendlyByteBuf,DialogueInputPacket> STREAM_CODEC=StreamCodec.of((b,p)->{
        b.writeUUID(p.session); b.writeInt(p.revision); b.writeInt(p.choice); b.writeBoolean(p.cancel);
    },b->new DialogueInputPacket(b.readUUID(),b.readInt(),b.readInt(),b.readBoolean()));
    @Override public Type<DialogueInputPacket> type(){return TYPE;}
    public static void handle(DialogueInputPacket p,IPayloadContext c){c.enqueueWork(()->{
        if(c.player() instanceof ServerPlayer player) net.mcreator.mcanomalyarchives.dialogue.StoryPlayer.input(player,p);
    });}
}
