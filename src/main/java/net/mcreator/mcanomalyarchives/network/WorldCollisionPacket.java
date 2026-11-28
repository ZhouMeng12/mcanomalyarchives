package net.mcreator.mcanomalyarchives.network;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.mcreator.mcanomalyarchives.McanomalyarchivesMod;
import net.mcreator.mcanomalyarchives.anomaly.world.WorldCollisionRules;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Bounded surface proxy; inventories and block-entity NBT never cross this visual channel. */
@EventBusSubscriber(modid="mcanomalyarchives")
public record WorldCollisionPacket(ResourceLocation dimension,int slot,BlockPos from,BlockPos to,int phase,int age,boolean interior,List<Sample> samples) implements CustomPacketPayload {
    public record Sample(int offset,int state,int height){}
    public static final Type<WorldCollisionPacket> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("mcanomalyarchives","world_collision"));
    public static final StreamCodec<RegistryFriendlyByteBuf,WorldCollisionPacket> CODEC=StreamCodec.of((b,p)->{
        b.writeResourceLocation(p.dimension);b.writeVarInt(p.slot);b.writeBlockPos(p.from);b.writeBlockPos(p.to);b.writeVarInt(p.phase);b.writeVarInt(p.age);b.writeBoolean(p.interior);
        b.writeVarInt(p.samples.size());for(var sample:p.samples){b.writeInt(sample.offset);b.writeVarInt(sample.state);b.writeVarInt(sample.height);}
    },b->{
        var dim=b.readResourceLocation();int slot=b.readVarInt();BlockPos from=b.readBlockPos(),to=b.readBlockPos();int phase=b.readVarInt(),age=b.readVarInt();boolean inside=b.readBoolean();
        int count=b.readVarInt();if(count<0||count>WorldCollisionRules.SAMPLE_LIMIT||phase<0||phase>5||age<0||age>100000)throw new IllegalArgumentException("Invalid collision scene");
        List<Sample> samples=new ArrayList<>();for(int i=0;i<count;i++){int offset=b.readInt(),state=b.readVarInt(),height=b.readVarInt();if(height<1||height>129||state<0)throw new IllegalArgumentException("Invalid collision sample");samples.add(new Sample(offset,state,height));}
        return new WorldCollisionPacket(dim,slot,from,to,phase,age,inside,List.copyOf(samples));
    });
    @Override public Type<WorldCollisionPacket> type(){return TYPE;}
    public static void handle(WorldCollisionPacket p,IPayloadContext context){
        if(context.flow()==net.minecraft.network.protocol.PacketFlow.CLIENTBOUND)context.enqueueWork(()->net.mcreator.mcanomalyarchives.client.world.WorldCollisionClient.accept(p));
    }
    @SubscribeEvent public static void register(FMLCommonSetupEvent event){McanomalyarchivesMod.addNetworkMessage(TYPE,CODEC,WorldCollisionPacket::handle);}
}
