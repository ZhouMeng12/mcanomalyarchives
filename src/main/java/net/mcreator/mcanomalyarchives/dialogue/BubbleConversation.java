package net.mcreator.mcanomalyarchives.dialogue;

import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.mcreator.mcanomalyarchives.entity.ControllableMonster;
import net.mcreator.mcanomalyarchives.network.DialogueFramePacket;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

@EventBusSubscriber(modid="mcanomalyarchives")
public final class BubbleConversation {
    private static final Map<UUID,Talk> talks=new HashMap<>();
    private static final class Talk {
        final UUID id=UUID.randomUUID();final ServerPlayer player;final ControllableMonster actor;final List<DialogueLine> lines;
        int index,revision,revealTicks;long expires,lastClick;boolean revealed;
        Talk(ServerPlayer p,ControllableMonster a,List<DialogueLine> lines){player=p;actor=a;this.lines=lines;}
    }
    public static void greet(ServerPlayer p,ControllableMonster actor,List<DialogueLine> lines){
        Talk current=talks.get(p.getUUID());
        if(current!=null && current.actor==actor){
            long now=p.level().getGameTime();if(now-current.lastClick<5)return;current.lastClick=now;
            if(!current.revealed){current.revealed=true;current.expires=now+80;send(current,4);}
            else if(++current.index<current.lines.size())show(current);else stop(p);
            return;
        }
        if(lines.isEmpty())return;
        String key="DialogueGreeting_"+actor.getUUID();int count=p.getPersistentData().getInt(key);
        List<DialogueLine> ordered=new ArrayList<>();
        if(count==0)ordered.add(lines.get(0));
        else if(p.getHealth()<p.getMaxHealth()*.4f)ordered.add(DialogueLine.text("你受伤了？先找个安全的地方休息一下。"));
        for(int i=0;i<lines.size();i++){
            DialogueLine line=lines.get(Math.floorMod(count+i,lines.size()));
            if(!ordered.contains(line))ordered.add(line);
        }
        String last=p.getPersistentData().getString(key+"Last");
        if(ordered.size()>1 && ordered.getFirst().text().equals(last))Collections.rotate(ordered,-1);
        if(say(p,actor,ordered)){
            p.getPersistentData().putInt(key,count==Integer.MAX_VALUE?1:count+1);
            if(count>0)net.mcreator.mcanomalyarchives.events.SanityRecoveryHandler.conversation(p,actor);
        }
    }
    public static boolean say(ServerPlayer p,ControllableMonster actor,List<DialogueLine> lines){
        if(StoryPlayer.isRunning(p) || lines.isEmpty())return false;
        stop(p);
        if(!DialogueActors.acquire(p,actor)){p.displayClientMessage(Component.literal("对方现在不方便交谈。"),true);return false;}
        Talk t=new Talk(p,actor,List.copyOf(lines));talks.put(p.getUUID(),t);show(t);return true;
    }
    private static void show(Talk t){
        t.player.getPersistentData().putString("DialogueGreeting_"+t.actor.getUUID()+"Last",t.lines.get(t.index).text());
        t.revision++;t.revealed=false;t.lastClick=t.player.level().getGameTime();
        t.revealTicks=new DialogueText(t.lines.get(t.index).text()).length()*20/24+1;
        t.expires=t.lastClick+Math.max(t.revealTicks+80,t.lines.get(t.index).durationTicks()+60);t.actor.dialoguePose(2);send(t,3);
    }
    private static void send(Talk t,int mode){
        DialogueLine line=t.lines.get(Math.min(t.index,t.lines.size()-1));
        PacketDistributor.sendToPlayer(t.player,new DialogueFramePacket(t.id,t.revision,t.actor.getId(),mode,
                t.actor.getName().getString(),line.text(),line.image()==null?"":line.image(),"",List.of()));
    }
    public static void stop(ServerPlayer p){Talk t=talks.remove(p.getUUID());if(t!=null){send(t,5);DialogueActors.release(p);}}
    @SubscribeEvent public static void tick(ServerTickEvent.Post e){
        for(Talk t:List.copyOf(talks.values())){
            long now=t.player.level().getGameTime();
            if(!DialogueActors.owned(t.player,t.actor) || now>=t.expires){stop(t.player);continue;}
            // Natural completion and right-click reveal share the same subsequent-click behaviour.
            if(!t.revealed && now-t.lastClick>=t.revealTicks)t.revealed=true;
        }
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent e){talks.clear();}
}
