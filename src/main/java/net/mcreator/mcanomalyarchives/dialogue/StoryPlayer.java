package net.mcreator.mcanomalyarchives.dialogue;

import java.util.*;
import java.nio.charset.StandardCharsets;
import net.mcreator.mcanomalyarchives.codex.*;
import net.mcreator.mcanomalyarchives.entity.ControllableMonster;
import net.mcreator.mcanomalyarchives.init.McanomalyarchivesModItems;
import net.mcreator.mcanomalyarchives.network.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Server-owned story snapshots. Text advances by acknowledged node, never by client-selected labels. */
@EventBusSubscriber(modid="mcanomalyarchives")
public final class StoryPlayer {
    private static final Map<UUID,Session> sessions=new HashMap<>();
    private static final class Session {
        final UUID id=UUID.randomUUID(); final ServerPlayer player; final ControllableMonster actor;
        final Story story; final String name; final DialogueTurn turn=new DialogueTurn();
        final int bookSlot; final ItemStack book;
        List<Story.Node> nodes; int index; List<Story.Option> options=List.of();
        String speaker=""; long waitUntil, deadline, earliest; boolean exchanged; int pose=0;
        Session(ServerPlayer p,ControllableMonster a,Story story,String name){
            player=p;actor=a;this.story=story;this.name=name;nodes=story.nodes(Story.START_LABEL);
            bookSlot=p.getInventory().selected;book=p.getInventory().getItem(bookSlot).copyWithCount(1);
        }
    }
    private StoryPlayer(){}
    public static boolean isRunning(ServerPlayer player){return sessions.containsKey(player.getUUID());}
    public static boolean play(ServerPlayer player,Entity speaker,String name){
        if(isRunning(player))return false;
        if(!(speaker instanceof ControllableMonster actor))return false;
        Story story=StoryLoader.get(name);
        if(story==null || !story.isUsable())return false;
        BubbleConversation.stop(player);
        if(!DialogueActors.acquire(player,actor)){
            player.displayClientMessage(net.minecraft.network.chat.Component.literal("对方现在不方便交谈。"),true);return true;
        }
        Session s=new Session(player,actor,story,name);sessions.put(player.getUUID(),s);pump(s);return true;
    }
    public static void stop(ServerPlayer player){
        Session s=sessions.remove(player.getUUID());if(s==null)return;
        s.turn.close();send(s,0,"",List.of(),"");DialogueActors.release(player);
    }
    public static void input(ServerPlayer p,DialogueInputPacket packet){
        Session s=sessions.get(p.getUUID());
        if(s==null || s.player!=p || !s.id.equals(packet.session()))return;
        if(packet.cancel()){stop(p);return;}
        if(!DialogueActors.owned(p,s.actor) || p.level()!=s.actor.level() || !p.isAlive()
                || p.distanceToSqr(s.actor)>64){stop(p);return;}
        if(p.level().getGameTime()<s.earliest)return;
        boolean choice=s.turn.kind()==DialogueTurn.Kind.CHOICE;
        if(!s.turn.accept(packet.revision(),packet.choice()))return;
        if(choice){s.nodes=s.story.nodes(s.options.get(packet.choice()).target());s.index=0;}
        pump(s);
    }
    /** Legacy packets cannot advance the new identified sessions. */
    public static void onAnswer(ServerPlayer player,int choiceId,int index){}
    private static void pump(Session s){
        StoryCursor cursor=new StoryCursor(s.story,s.nodes,s.index);
        for(Story.Node node;(node=cursor.next())!=null;){
            s.nodes=cursor.nodes();s.index=cursor.index();
            switch(node.kind()){
                case LINE -> {s.speaker=node.speaker();line(s,node.text(),node.image()==null?"":node.image());return;}
                case CHOICE -> {
                    if(node.options().isEmpty())continue;
                    s.options=node.options().stream().limit(16).toList();s.turn.show(DialogueTurn.Kind.CHOICE,s.options.size());
                    s.actor.dialoguePose(1);s.deadline=now(s)+3600;s.earliest=now(s)+4;
                    send(s,2,node.prompt(),s.options.stream().map(Story.Option::text).toList(),"");return;
                }
                case WAIT -> {s.turn.show(DialogueTurn.Kind.WAIT,0);s.waitUntil=now(s)+Math.max(1,node.ticks());send(s,6,Integer.toString(node.ticks()),List.of(),"");return;}
                case ACTION -> {if(!action(s,node.text()))return;}
                case END -> {stop(s.player);return;}
                default -> { }
            }
        }
        if(cursor.failure()!=null)DialogueLog.warn(s.name,cursor.failure());
        stop(s.player);
    }
    private static long now(Session s){return s.player.level().getGameTime();}
    private static void line(Session s,String text,String image){
        s.turn.show(DialogueTurn.Kind.LINE,0);s.deadline=now(s)+3600;s.earliest=now(s);
        int pose=s.pose!=0?s.pose:(s.name.equals(CodexOriginStory.STORY_NAME)
                && s.actor instanceof net.mcreator.mcanomalyarchives.entity.SvanEntity?DialogueMotion.svanLine(text):1);
        s.actor.dialoguePose(pose);send(s,1,text,List.of(),image);s.pose=0;
    }
    private static void send(Session s,int mode,String text,List<String> options,String image){
        String key=UUID.nameUUIDFromBytes((s.name+"|"+s.story.labels().toString()+"|"+s.index+"|"+text)
                .getBytes(StandardCharsets.UTF_8)).toString();
        PacketDistributor.sendToPlayer(s.player,new DialogueFramePacket(s.id,s.turn.revision(),s.actor.getId(),mode,
                s.speaker.isBlank()?s.actor.getName().getString():s.speaker,text,image,key,options));
    }
    private static boolean action(Session s,String raw){
        String[] parts=raw.split(":",2);String name=parts[0].trim(),arg=parts.length>1?parts[1].trim():"";
        switch(name){
            case "take_book" -> {s.pose=6;if(!bookValid(s)){failure(s,"你的空白书不在原来的位置了。准备好以后再来找我吧。");return false;}}
            case "give_codex","exchange_codex" -> {
                if(s.exchanged || CodexOriginStory.hasReceived(s.player))return true;
                if(!bookValid(s)){failure(s,"先把原来的空白书准备好，我们再继续。");return false;}
                s.exchanged=true;
                if(!s.player.isCreative())s.player.getInventory().getItem(s.bookSlot).shrink(1);
                ItemStack reward=new ItemStack(McanomalyarchivesModItems.ANOMALY_CODEX.get());
                if(!s.player.getInventory().add(reward))s.player.drop(reward,false,false);
                CodexOriginStory.markReceived(s.player);s.actor.dialoguePose(4);s.pose=4;
            }
            case "pose" -> s.pose=switch(arg){case "nod"->2;case "offer_book"->4;case "shake"->5;case "look_book"->6;case "talk","explain"->3;case "think"->7;case "point_up"->8;case "warn"->9;case "shrug"->10;default->1;};
            case "sound" -> {var id=ResourceLocation.tryParse(arg);if(id!=null && BuiltInRegistries.SOUND_EVENT.containsKey(id))
                s.actor.level().playSound(null,s.actor.blockPosition(),BuiltInRegistries.SOUND_EVENT.get(id),SoundSource.NEUTRAL,.6f,1);}
            case "unlock" -> {int index=AnomalyCodex.indexOf(arg);if(index>=0)AnomalyCodex.unlock(s.player,index,s.player.serverLevel());}
            default -> DialogueLog.warn(s.name,"未知动作："+raw);
        }
        return true;
    }
    private static boolean bookValid(Session s){
        ItemStack current=s.player.getInventory().getItem(s.bookSlot);
        return CodexOriginStory.isBlankBook(current) && ItemStack.isSameItemSameComponents(current,s.book);
    }
    private static void failure(Session s,String text){s.speaker="";s.nodes=List.of();s.index=0;s.pose=5;line(s,text,"");}
    @SubscribeEvent public static void tick(ServerTickEvent.Post e){
        StoryLoader.tick(e.getServer().getTickCount());
        for(Session s:List.copyOf(sessions.values())){
            if(!DialogueActors.owned(s.player,s.actor)){stop(s.player);continue;}
            if(s.turn.kind()==DialogueTurn.Kind.WAIT){if(now(s)>=s.waitUntil)pump(s);}
            else if(now(s)>=s.deadline)stop(s.player);
        }
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e){if(e.getEntity() instanceof ServerPlayer p)DialogueActors.end(p);}
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent e){if(e.getEntity() instanceof ServerPlayer p)DialogueActors.end(p);}
    @SubscribeEvent public static void clone(PlayerEvent.Clone e){
        if(e.getOriginal() instanceof ServerPlayer p)DialogueActors.end(p);
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent e){sessions.clear();}
}
