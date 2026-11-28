package net.mcreator.mcanomalyarchives.client;

import net.minecraft.client.Minecraft;
import net.mcreator.mcanomalyarchives.events.AddictionClientHandler;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.level.ClipContext;
import net.minecraft.core.BlockPos;

/** Episodic misperception, never real entities or damage. */
public final class SanityScreenEffects {
    public static float vignetteStrength,desaturationStrength,dazePulse,noiseIntensity,noiseDensity=1;
    public static Vec3 silhouette;
    private static int nextEpisode=600,remaining;
    private static Object world;
    public static void reset(){nextEpisode=600;remaining=0;silhouette=null;vignetteStrength=desaturationStrength=dazePulse=noiseIntensity=0;world=null;}
    public static void update(int sanity,Minecraft mc,LocalPlayer p,boolean detector){
        if(world!=mc.level){reset();world=mc.level;}
        if(!p.isAlive()||p.isCreative()||p.isSpectator()||sanity>=75){reset();world=mc.level;return;}
        if(mc.isPaused()||mc.screen!=null)return;
        if(SunshyVisionClient.active()||AddictionClientHandler.scare()>0){remaining=0;silhouette=null;vignetteStrength=0;return;}
        if(remaining>0){
            remaining--;
            vignetteStrength=(float)Math.sin(Math.PI*remaining/60f)*.35f;
            if(silhouette!=null&&(silhouette.add(0,1.4,0).subtract(p.getEyePosition()).normalize().dot(p.getLookAngle())>.97
                ||p.distanceToSqr(silhouette)<36||remaining==0))silhouette=null;
        }else vignetteStrength=0;
        if(--nextEpisode>0)return;
        nextEpisode=(sanity<25?500:sanity<50?800:1200)+p.getRandom().nextInt(400);
        remaining=sanity<50?60:0;
        Vec3 behind=p.position().subtract(p.getLookAngle().multiply(1,0,1).normalize().scale(4));
        mc.level.playLocalSound(behind.x,behind.y,behind.z,SoundEvents.GRASS_STEP,SoundSource.AMBIENT,.22f,.8f,false);
        if(sanity>=50)return;
        Vec3 direction=p.getLookAngle().multiply(1,0,1).normalize().yRot(p.getRandom().nextBoolean()?.55f:-.55f);
        Vec3 at=p.position().add(direction.scale(14+p.getRandom().nextInt(7)));
        if(!mc.level.hasChunkAt(BlockPos.containing(at)))return;
        var ground=mc.level.clip(new ClipContext(at.add(0,5,0),at.add(0,-6,0),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
        if(ground.getType()!=HitResult.Type.BLOCK)return;
        Vec3 candidate=ground.getLocation();
        if(!mc.level.noCollision(new net.minecraft.world.phys.AABB(candidate.x-.35,candidate.y+.05,candidate.z-.35,candidate.x+.35,candidate.y+2.1,candidate.z+.35)))return;
        var sight=mc.level.clip(new ClipContext(p.getEyePosition(),candidate.add(0,1.4,0),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
        if(sight.getType()==HitResult.Type.MISS)silhouette=candidate;
    }
}
