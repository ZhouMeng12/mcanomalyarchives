package net.mcreator.mcanomalyarchives.events;

import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.bus.api.SubscribeEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.entity.JukeboxBlockEntity;
import net.minecraft.world.InteractionHand;
import net.mcreator.mcanomalyarchives.init.*;
import net.mcreator.mcanomalyarchives.sanity.*;
import net.mcreator.mcanomalyarchives.entity.*;


public class SanityRecoveryHandler {
    public static void init(){NeoForge.EVENT_BUS.register(new SanityRecoveryHandler());}
    private static boolean eligible(ServerPlayer p){return p.isAlive()&&!p.isCreative()&&!p.isSpectator();}
    private static boolean dangerous(ServerPlayer p){
        if(p.isOnFire()||p.getAirSupply()<40||p.hurtTime>0)return true;
        return !p.level().getEntitiesOfClass(Monster.class,p.getBoundingBox().inflate(10),
            m->m.isAlive() && (m.getTarget()==p || (!(m instanceof ControllableMonster)&&m.distanceToSqr(p)<64&&m.hasLineOfSight(p)))).isEmpty();
    }
    public static boolean pressured(ServerPlayer p){
        return MentalState.data(p).getLong("pressureUntil")>MentalState.now(p)
            ||p.hasEffect(McanomalyarchivesModMobEffects.SAD)||p.hasEffect(McanomalyarchivesModMobEffects.ADDICTE)
            ||p.level().dimension().location().getPath().equals("cloud_dem")
            ||(p.hasEffect(FieldAnomalies.INFECTION)&&p.level().getMaxLocalRawBrightness(p.blockPosition())>=9)
            ||dangerous(p);
    }
    @SubscribeEvent public void tick(PlayerTickEvent.Post e){
        if(!(e.getEntity() instanceof ServerPlayer p)||!eligible(p)||p.tickCount%20!=0)return;
        var d=MentalState.data(p);long now=MentalState.now(p);
        var sanity=p.getData(McanomalyarchivesModAttachments.PLAYER_SANITY);
        if(d.getLong("lossRevision")!=sanity.lossRevision()){
            d.putLong("lossRevision",sanity.lossRevision());d.putLong("disturbedUntil",now+300);
        }
        boolean pressure=pressured(p);
        if(pressure)d.putLong("disturbedUntil",now+300);
        boolean settled=!pressure&&MentalRules.settled(now,d.getLong("disturbedUntil"));
        int mood=0,strength=35;
        if(d.getLong("comfortUntil")>now){mood=d.getInt("comfortMood");strength=d.getInt("comfortStrength");}
        if(d.getLong("pressureUntil")>now){mood=d.getInt("pressureMood");strength=d.getInt("pressureStrength");}
        var sad=p.getEffect(McanomalyarchivesModMobEffects.SAD);
        if(sad!=null){mood=2;strength=Math.min(99,45+sad.getAmplifier()*10+Math.min(14,sad.getDuration()/100));}
        if(pressure&&mood!=2){mood=4;strength=p.hasEffect(FieldAnomalies.INFECTION)?85:65;}
        // Sample nearby comforts every five seconds, never load surrounding chunks.
        if(p.tickCount%100==0){
            boolean fire=false,music=false;
            for(BlockPos pos:BlockPos.betweenClosed(p.blockPosition().offset(-4,-2,-4),p.blockPosition().offset(4,2,4))){
                if(!p.level().hasChunkAt(pos))continue;
                var state=p.level().getBlockState(pos);
                if(state.getBlock() instanceof CampfireBlock&&state.getValue(CampfireBlock.LIT)&&!p.hasEffect(FieldAnomalies.INFECTION))fire=true;
                if(p.level().getBlockEntity(pos) instanceof JukeboxBlockEntity box&&box.getSongPlayer().isPlaying()
                    &&BuiltInRegistries.ITEM.getKey(box.getTheItem().getItem()).getNamespace().equals("minecraft"))music=true;
            }
            d.putBoolean("campfire",fire);d.putBoolean("music",music);
        }
        boolean seated=p.getVehicle() instanceof SittingEnityEntity;
        boolean supported=d.getLong("supportUntil")>now;
        boolean resting=seated||d.getBoolean("campfire")||d.getBoolean("music")||supported;
        int recovery=pressure?0:!settled?1:sanity.getSanity()>=100?4:resting?3:2;
        // Sleep must last at least five seconds. No repeated bed-click bonus.
        if(p.isSleeping()){
            int sleep=d.getInt("sleepTicks")+20;d.putInt("sleepTicks",sleep);
            if(sleep==100){
                if(settled&&MentalState.cooldown(p,"sleepCooldown",12000)){restore(p,15);MentalState.comfort(p,3,65,1200);}
                else if(!settled)p.displayClientMessage(Component.literal("尚未平静下来，先脱离危险、稳定片刻再休息。"),true);
            }
        }else d.putInt("sleepTicks",0);
        var progress=MentalRules.advanceRecovery(d.getInt("restTicks"),settled&&p.getFoodData().getFoodLevel()>0,
            MentalRules.interval(seated,d.getBoolean("campfire"),d.getBoolean("music"),supported));
        d.putInt("restTicks",progress.ticks());if(progress.gained())restore(p,1);
        MentalState.update(p,mood,strength,recovery);
    }
    private static void restore(ServerPlayer p,int amount){
        var sanity=p.getData(McanomalyarchivesModAttachments.PLAYER_SANITY);int before=sanity.getSanity();
        sanity.increaseSanity(amount);if(before!=sanity.getSanity())PlayerSanity.syncToClient(p);
    }
    @SubscribeEvent public void meal(LivingEntityUseItemEvent.Finish e){
        if(!(e.getEntity() instanceof ServerPlayer p)||!eligible(p))return;
        var food=e.getItem().get(DataComponents.FOOD);
        if(food==null||food.nutrition()<4)return;
        String key="meal_"+BuiltInRegistries.ITEM.getKey(e.getItem().getItem());
        var d=MentalState.data(p);long now=MentalState.now(p);
        if(d.getLong("mealCooldown")>now||d.getLong(key)>now)return;
        d.putLong("mealCooldown",now+6000);d.putLong(key,now+12000);
        MentalState.comfort(p,3,65,1200);
        if(!pressured(p))restore(p,3);
    }
    /** Called only after a real greeting has been accepted by the dialogue controller. */
    public static void conversation(ServerPlayer p,ControllableMonster actor){
        if(!eligible(p)||actor.getTarget()!=null||p.distanceToSqr(actor)>36||pressured(p))return;
        if(!MentalState.cooldown(p,"conversationCooldown",6000))return;
        MentalState.data(p).putLong("supportUntil",MentalState.now(p)+1200);
        MentalState.comfort(p,1,60,1200);restore(p,4);
    }
    @SubscribeEvent public void assist(PlayerInteractEvent.EntityInteract e){
        if(e.getHand()!=InteractionHand.MAIN_HAND||!(e.getEntity() instanceof ServerPlayer helper)
            ||!(e.getTarget() instanceof ServerPlayer target)||!helper.isShiftKeyDown()
            ||!helper.getMainHandItem().isEmpty()||helper.distanceToSqr(target)>16||!eligible(target)
            ||!helper.hasLineOfSight(target)||pressured(helper)||pressured(target))return;
        if(!MentalState.cooldown(target,"assistCooldown",2400))return;
        MentalState.data(target).putLong("supportUntil",MentalState.now(target)+1200);restore(target,5);
        MentalState.comfort(target,3,50,1200);
        target.displayClientMessage(Component.literal(helper.getName().getString()+"正在安抚你，呼吸逐渐平稳。"),true);
        helper.displayClientMessage(Component.literal("你陪对方缓了一会儿。"),true);
    }
    @SubscribeEvent public void clone(PlayerEvent.Clone e){
        if(e.isWasDeath())e.getEntity().getPersistentData().remove("ArchiveMental");
        else if(e.getOriginal().getPersistentData().contains("ArchiveMental"))
            e.getEntity().getPersistentData().put("ArchiveMental",e.getOriginal().getPersistentData().getCompound("ArchiveMental").copy());
    }
}
