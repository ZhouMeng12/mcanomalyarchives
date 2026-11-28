package net.mcreator.mcanomalyarchives.anomaly.sunshy;

import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.phys.*;
import net.mcreator.mcanomalyarchives.init.*;
import net.mcreator.mcanomalyarchives.sanity.PlayerSanity;
import net.neoforged.bus.api.*;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

@EventBusSubscriber(modid="mcanomalyarchives")
public final class SunshyInfection {
    public static final String AGE="ArchiveSunshyAge",EXPOSURE="ArchiveSunshyExposure";
    public static boolean susceptible(LivingEntity e){return e.isAlive()&&(!(e instanceof Player p)||!p.isCreative()&&!p.isSpectator())&&(e instanceof Player||e instanceof net.minecraft.world.entity.npc.AbstractVillager||e instanceof net.minecraft.world.entity.monster.AbstractIllager||e instanceof net.mcreator.mcanomalyarchives.entity.ControllableMonster);}
    public static boolean visible(LivingEntity e,BlockPos p){return Vec3.atCenterOf(p).subtract(e.getEyePosition()).normalize().dot(e.getLookAngle())>.75&&e.level().clip(new ClipContext(e.getEyePosition(),Vec3.atCenterOf(p),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,e)).getType()==HitResult.Type.MISS;}
    public static void expose(LivingEntity e){
        var data=e.getPersistentData();long now=e.level().getGameTime();if(data.getLong("SunshyLastExposure")==now)return;data.putLong("SunshyLastExposure",now);
        if(data.contains(AGE))return;int exposure=data.getInt(EXPOSURE)+20;data.putInt(EXPOSURE,exposure);
        if(exposure==20&&e instanceof ServerPlayer p)p.displayClientMessage(Component.translatable("message.mcanomalyarchives.sunshy_smell"),true);
        if(exposure>=100){data.putInt(AGE,0);applyPhotophobia(e,0);if(e instanceof ServerPlayer observer)net.mcreator.mcanomalyarchives.codex.CodexObservations.record(observer,"sunshy_infection");}
    }
    @SubscribeEvent public static void tick(EntityTickEvent.Post event){
        if(!(event.getEntity() instanceof LivingEntity e)||!(e.level() instanceof ServerLevel level)||!e.isAlive()||e.tickCount%20!=0)return;
        var data=e.getPersistentData();if(!data.contains(AGE)){
            if(data.contains(EXPOSURE)&&level.getGameTime()-data.getLong("SunshyLastExposure")>40)data.putInt(EXPOSURE,Math.max(0,data.getInt(EXPOSURE)-20));return;
        }
        if(e instanceof Player p&&(p.isCreative()||p.isSpectator()))return;
        int age=Math.min(SunshyRules.INCUBATION,data.getInt(AGE)+20);data.putInt(AGE,age);int stage=SunshyRules.stage(age);
        applyPhotophobia(e,stage);
        int light=level.getMaxLocalRawBrightness(e.blockPosition());
        if(e instanceof ServerPlayer p&&light>=9&&p.tickCount%1200==0){var sanity=p.getData(McanomalyarchivesModAttachments.PLAYER_SANITY);sanity.reduceSanity(1+stage);PlayerSanity.syncToClient(p);}
        if(stage>=1&&light>=9)e.addEffect(new MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN,40,Math.min(stage-1,2),false,false));
        if(stage>=1&&e instanceof PathfinderMob mob&&e.tickCount%40==0){
            var people=level.getEntitiesOfClass(LivingEntity.class,e.getBoundingBox().inflate(8),other->other!=e&&susceptible(other));
            Vec3 best=null;double score=shelterScore(level,e.position(),people,stage);
            for(int i=0;i<16;i++){Vec3 spot=DefaultRandomPos.getPos(mob,12,5);if(spot==null)continue;double candidate=shelterScore(level,spot,people,stage);if(candidate<score){best=spot;score=candidate;}}
            if(best!=null)mob.getNavigation().moveTo(best.x,best.y,best.z,.65);
            if(stage>=2&&light>=9){float yaw=Math.floorMod(level.getDayTime(),24000)<6000?90:-90;mob.setYHeadRot(yaw);}
        }
        if(SunshyRules.mature(age)){
            BlockPos place=findPlanting(level,e.blockPosition());if(place==null)return;
            e.hurt(e.damageSources().genericKill(),Float.MAX_VALUE);
            if(e.isAlive())return;
            DoublePlantBlock.placeAt(level,FieldAnomalies.SUNSHY.get().defaultBlockState(),place,3);

        }
    }
    /** Keep the disease visible without a constantly blinking three-second HUD timer. */
    private static void applyPhotophobia(LivingEntity entity,int stage){
        var current=entity.getEffect(FieldAnomalies.INFECTION);
        if(current==null||current.getAmplifier()!=stage||!current.isInfiniteDuration()||!current.showIcon()||current.isVisible())
            entity.addEffect(new MobEffectInstance(FieldAnomalies.INFECTION,MobEffectInstance.INFINITE_DURATION,stage,false,false,true));
    }
    private static double shelterScore(ServerLevel level,Vec3 spot,java.util.List<LivingEntity> people,int stage){
        double score=level.getMaxLocalRawBrightness(BlockPos.containing(spot))*2;
        for(var person:people)score+=Math.max(0,8-person.position().distanceTo(spot))*stage;
        return score;
    }
    static BlockPos findPlanting(ServerLevel level,BlockPos origin){
        for(int r=0;r<=4;r++)for(int x=-r;x<=r;x++)for(int z=-r;z<=r;z++)for(int y=2;y>=-4;y--){
            if(Math.max(Math.abs(x),Math.abs(z))!=r)continue;BlockPos p=origin.offset(x,y,z);
            if(!level.hasChunkAt(p)||!level.getWorldBorder().isWithinBounds(p)||level.isOutsideBuildHeight(p.above()))continue;
            if(level.getBlockState(p).isAir()&&level.getBlockState(p.above()).isAir()&&level.getBlockState(p.below()).isFaceSturdy(level,p.below(),Direction.UP))return p;
        }return null;
    }
    @SubscribeEvent public static void root(BlockEvent.BreakEvent event){if(event.getPlayer().isCreative())return;
        var level=event.getLevel();if(level.getBlockState(event.getPos()).is(FieldAnomalies.SUNSHY.get())||level.getBlockState(event.getPos().above()).is(FieldAnomalies.SUNSHY.get()))event.setCanceled(true);
    }
    @SubscribeEvent public static void blast(net.neoforged.neoforge.event.level.ExplosionEvent.Detonate event){event.getAffectedBlocks().removeIf(p->event.getLevel().getBlockState(p).is(FieldAnomalies.SUNSHY.get())||event.getLevel().getBlockState(p.above()).is(FieldAnomalies.SUNSHY.get()));}
    @SubscribeEvent public static void clone(PlayerEvent.Clone event){if(!event.isWasDeath()){var old=event.getOriginal().getPersistentData();if(old.contains(AGE))event.getEntity().getPersistentData().putInt(AGE,old.getInt(AGE));}else{event.getEntity().getPersistentData().remove(AGE);event.getEntity().getPersistentData().remove(EXPOSURE);event.getEntity().getPersistentData().remove("PoppyCorpseCreated");}}
    @SubscribeEvent public static void piston(net.neoforged.neoforge.event.level.PistonEvent.Pre event){
        var resolver=event.getStructureHelper();if(resolver==null||!resolver.resolve())return;
        for(var pos:resolver.getToPush())if(event.getLevel().getBlockState(pos.above()).is(FieldAnomalies.SUNSHY.get())){event.setCanceled(true);return;}
    }
    private SunshyInfection(){}
}
