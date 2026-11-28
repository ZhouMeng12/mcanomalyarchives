package net.mcreator.mcanomalyarchives.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import org.joml.Matrix4f;

@EventBusSubscriber(modid="mcanomalyarchives",value=Dist.CLIENT)
public final class SanityPhantomRenderer {
    @SubscribeEvent public static void render(RenderLevelStageEvent e){
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS||SanityScreenEffects.silhouette==null)return;
        var mc=Minecraft.getInstance();if(mc.player==null||mc.screen!=null||SunshyVisionClient.active())return;
        var at=SanityScreenEffects.silhouette;var camera=e.getCamera().getPosition();var pose=e.getPoseStack();
        var buffers=mc.renderBuffers().bufferSource();var type=RenderType.debugQuads();
        pose.pushPose();
        try{
            pose.translate(at.x-camera.x,at.y-camera.y,at.z-camera.z);
            pose.mulPose(Axis.YP.rotationDegrees(-e.getCamera().getYRot()));
            var out=buffers.getBuffer(type);var m=pose.last().pose();
            quad(out,m,-.23f,1.55f,.23f,2);quad(out,m,-.25f,.65f,.25f,1.55f);
            quad(out,m,-.24f,0,-.025f,.65f);quad(out,m,.025f,0,.24f,.65f);
            quad(out,m,-.42f,.6f,-.25f,1.5f);quad(out,m,.25f,.6f,.42f,1.5f);
            buffers.endBatch(type);
        }finally{pose.popPose();}
    }
    private static void quad(VertexConsumer v,Matrix4f m,float x,float y,float X,float Y){
        v.addVertex(m,x,y,0).setColor(18,22,20,150);v.addVertex(m,X,y,0).setColor(18,22,20,150);
        v.addVertex(m,X,Y,0).setColor(18,22,20,150);v.addVertex(m,x,Y,0).setColor(18,22,20,150);
    }
}
