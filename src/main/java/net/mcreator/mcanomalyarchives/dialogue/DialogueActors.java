package net.mcreator.mcanomalyarchives.dialogue;

import java.util.*;
import net.mcreator.mcanomalyarchives.entity.ControllableMonster;
import net.mcreator.mcanomalyarchives.anomaly.purple.PurpleStoryModule;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.goal.Goal;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** A lease pauses conflicting goals without changing follow/stay state or removing AI. */
@EventBusSubscriber(modid="mcanomalyarchives")
public final class DialogueActors {
    private record Lease(ServerPlayer player, ControllableMonster actor) { }
    private static final Map<UUID,Lease> leases=new HashMap<>();
    public static boolean acquire(ServerPlayer p, ControllableMonster actor){
        Lease current=leases.get(actor.getUUID());
        if(current!=null)return current.player==p;
        if(!safe(p,actor) || PurpleStoryModule.hasActive(p))return false;
        if(leases.values().stream().anyMatch(l->l.player==p))return false;
        leases.put(actor.getUUID(),new Lease(p,actor));
        actor.getNavigation().stop(); actor.setDeltaMovement(0,actor.getDeltaMovement().y,0);
        actor.dialoguePose(1); return true;
    }
    public static boolean occupied(ControllableMonster actor){return leases.containsKey(actor.getUUID());}
    public static boolean owned(ServerPlayer p,ControllableMonster a){var l=leases.get(a.getUUID());return l!=null && l.player==p;}
    public static void release(ServerPlayer p){
        for(var l:List.copyOf(leases.values())) if(l.player==p){leases.remove(l.actor.getUUID()); l.actor.dialoguePose(0);}
    }
    private static boolean safe(ServerPlayer p,ControllableMonster a){
        return p.isAlive() && !p.isRemoved() && !p.isSpectator() && a.isAlive() && !a.isRemoved()
                && p.level()==a.level() && p.distanceToSqr(a)<=64 && a.getTarget()==null
                && !p.isOnFire() && !p.isInWaterOrBubble() && p.fallDistance<2
                && !a.isOnFire() && !a.isInWaterOrBubble() && a.onGround()
                && p.getServer().getPlayerList().getPlayer(p.getUUID())==p;
    }
    public static void end(ServerPlayer p){StoryPlayer.stop(p); BubbleConversation.stop(p); release(p);}
    @SubscribeEvent public static void tick(ServerTickEvent.Post e){
        for(var l:List.copyOf(leases.values()))
            if(!safe(l.player,l.actor) || PurpleStoryModule.hasActive(l.player))end(l.player);
    }
    @SubscribeEvent public static void hurt(LivingIncomingDamageEvent e){
        for(var l:List.copyOf(leases.values()))if(e.getEntity()==l.player || e.getEntity()==l.actor)end(l.player);
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent e){leases.clear();}
    public static Goal goal(ControllableMonster actor){return new Goal(){
        {setFlags(EnumSet.of(Flag.MOVE,Flag.LOOK));}
        @Override public boolean canUse(){return occupied(actor);}
        @Override public boolean canContinueToUse(){return canUse();}
        @Override public boolean requiresUpdateEveryTick(){return true;}
        @Override public void tick(){
            var l=leases.get(actor.getUUID()); if(l==null)return;
            actor.getNavigation().stop();
            actor.getLookControl().setLookAt(l.player,12,12);
            double dx=l.player.getX()-actor.getX(),dz=l.player.getZ()-actor.getZ();
            float yaw=(float)Math.toDegrees(Math.atan2(dz,dx))-90;
            actor.setYRot(actor.getYRot()+net.minecraft.util.Mth.wrapDegrees(yaw-actor.getYRot())*.15f);
            actor.yBodyRot=actor.getYRot();
        }
    };}
}
