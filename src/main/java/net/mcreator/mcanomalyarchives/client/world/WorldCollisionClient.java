package net.mcreator.mcanomalyarchives.client.world;

import java.util.*;
import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import net.mcreator.mcanomalyarchives.anomaly.world.*;
import net.mcreator.mcanomalyarchives.client.renderer.WorldGateRenderer;
import net.mcreator.mcanomalyarchives.network.WorldCollisionPacket;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/** A bounded surface proxy and world-space shock fronts. No entities, drops, or inventory snapshots. */
@EventBusSubscriber(modid="mcanomalyarchives",value=Dist.CLIENT)
public final class WorldCollisionClient {
    private record Scene(WorldCollisionPacket packet,List<WorldCollisionPacket.Sample> samples,long received){}
    private static final Map<Integer,Scene> SCENES=new LinkedHashMap<>();
    private static Object levelIdentity;
    private static void level(Minecraft mc){if(levelIdentity!=mc.level){SCENES.clear();levelIdentity=mc.level;}}
    public static void accept(WorldCollisionPacket packet){
        Minecraft mc=Minecraft.getInstance();level(mc);
        if(mc.level==null||!mc.level.dimension().location().equals(packet.dimension()))return;
        if(packet.phase()==5){SCENES.remove(packet.slot());return;}
        Scene old=SCENES.get(packet.slot());var samples=packet.samples().isEmpty()&&old!=null?old.samples:packet.samples();
        if(!SCENES.containsKey(packet.slot())&&SCENES.size()>=8)SCENES.remove(SCENES.keySet().iterator().next());
        SCENES.put(packet.slot(),new Scene(packet,samples,mc.level.getGameTime()));
    }
    @SubscribeEvent public static void render(RenderLevelStageEvent event){
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_LEVEL)return;
        Minecraft mc=Minecraft.getInstance();level(mc);if(mc.level==null)return;
        long now=mc.level.getGameTime();SCENES.values().removeIf(s->now-s.received>40||now<s.received);
        if(SCENES.isEmpty())return;
        float partial=mc.getTimer().getGameTimeDeltaPartialTick(false);
        var buffers=mc.renderBuffers().bufferSource();
        for(Scene scene:SCENES.values()){
            var p=scene.packet;float age=p.age()+Math.min(5,now-scene.received)+partial;
            Vec3 target=Vec3.atCenterOf(p.to()),camera=event.getCamera().getPosition();
            if(camera.distanceToSqr(target)>512*512)continue;
            PoseStack pose=new PoseStack();pose.mulPose(event.getModelViewMatrix());
            Vec3 relative=target.subtract(camera);pose.translate(relative.x,relative.y,relative.z);
            geometry(scene,age,pose,buffers);
            if(p.interior()&&(p.phase()==1||p.phase()==2)){
                Vec3 center=p.phase()==1?Vec3.atCenterOf(p.from()):WorldCollisionRules.trajectory(Vec3.atCenterOf(p.from()),target,age/WorldCollisionRules.APPROACH);
                int stride=Math.max(1,(scene.samples.size()+319)/320);
                for(int i=0;i<scene.samples.size();i+=stride){var sample=scene.samples.get(i);
                    Vec3 offset=center.subtract(target).add(WorldRules.x(sample.offset()),WorldRules.y(sample.offset()),WorldRules.z(sample.offset()));
                    block(mc,pose,buffers,sample.state(),offset,6,sample.height(),6,0);
                }
            }
            float impact=p.phase()==3?age:p.phase()==4?age+100:-1;
            if(impact>=0&&impact<100&&!scene.samples.isEmpty()){
                for(int i=0;i<64;i++){
                    float t=(impact-i%7*2)/80f;if(t<0||t>1)continue;
                    double angle=i*2.399963,reach=(p.interior()?24:16)+(i%11)*4;
                    Vec3 offset=new Vec3(Math.cos(angle)*reach*t,Math.sin(Math.PI*t)*(22+i%9*4),Math.sin(angle)*reach*t);
                    var sample=scene.samples.get((i*13)%scene.samples.size());float size=(1-t)*(.6f+i%4*.35f);
                    block(mc,pose,buffers,sample.state(),offset,size,size,size,impact*(i%2==0?4:-3));
                }
            }
        }
        buffers.endBatch();
    }
    private static void geometry(Scene scene,float age,PoseStack pose,MultiBufferSource buffers){
        var p=scene.packet;var v=buffers.getBuffer(RenderType.DEBUG_QUADS);
        if(!p.interior()){
            float f=p.phase()<2?0:p.phase()==2?Math.clamp(age/WorldCollisionRules.APPROACH,0,1):1;
            float separation=8*(1-f*f*f),radius=p.phase()<3?2.2f+f*1.8f:p.phase()==3?Math.max(.5f,4-age*.12f):.5f;
            for(int side=-1;side<=1;side+=2){
                pose.pushPose();pose.translate(side*separation,Math.sin(age*.08)*separation*.2,0);
                WorldGateRenderer.sphere(v,pose.last().pose(),radius);
                pose.mulPose(Axis.XP.rotationDegrees(72));pose.mulPose(Axis.YP.rotationDegrees(age*2));
                WorldGateRenderer.ring(v,pose.last().pose(),radius*2.7f,radius*2.7f,radius*2.62f,radius*2.62f,0,255,184,101,190);
                pose.popPose();if(separation==0)break;
            }
        }
        if(p.phase()<3){
            float radius=20+((age*1.8f)%48);
            pose.pushPose();pose.mulPose(Axis.XP.rotationDegrees(90));
            WorldGateRenderer.ring(v,pose.last().pose(),radius,radius,radius-.16f,radius-.16f,0,238,171,106,70);
            pose.popPose();return;
        }
        float t=p.phase()==3?age:age+110;
        for(int i=0;i<3;i++){
            float a=t-i*8;if(a<0||a>110)continue;
            float radius=6+a*1.7f,alpha=(1-a/110f)*190;
            pose.pushPose();pose.mulPose(Axis.XP.rotationDegrees(i==0?90:i==1?30:145));pose.mulPose(Axis.YP.rotationDegrees(i*58));
            WorldGateRenderer.ring(v,pose.last().pose(),radius,radius,radius-1.1f,radius-1.1f,0,255,216-i*20,165-i*35,(int)alpha);
            WorldGateRenderer.ring(v,pose.last().pose(),radius+2,radius+2,radius+1.5f,radius+1.5f,0,233,139,81,(int)(alpha*.25f));
            pose.popPose();
        }
        float dust=p.phase()==3?Math.min(age,80):80+age*.45f;
        if(dust<125){
            float radius=8+dust*.7f,height=(float)Math.sin(Math.PI*Math.min(1,dust/125f))*60;
            for(int i=0;i<48;i++){
                double angle=i*Math.PI*2/48;
                pose.pushPose();pose.translate(Math.cos(angle)*radius,0,Math.sin(angle)*radius);pose.mulPose(Axis.YP.rotationDegrees(90-i*7.5f));
                WorldGateRenderer.quad(v,pose.last().pose(),-radius*.08f,-6,radius*.08f,height*(.65f+(i%5)*.08f),0,123,109,94,(int)(65*(1-dust/125)));
                pose.popPose();
            }
        }
    }
    private static void block(Minecraft mc,PoseStack pose,MultiBufferSource buffers,int state,Vec3 offset,float x,float y,float z,float rotation){
        var block=Block.stateById(state);if(block.isAir())return;
        pose.pushPose();pose.translate(offset.x,offset.y,offset.z);pose.mulPose(Axis.ZP.rotationDegrees(rotation));pose.mulPose(Axis.XP.rotationDegrees(rotation*.7f));pose.scale(x,y,z);
        mc.getBlockRenderer().renderSingleBlock(block,pose,buffers,LightTexture.FULL_BRIGHT,OverlayTexture.NO_OVERLAY);pose.popPose();
    }
    private WorldCollisionClient(){}
}
