package net.mcreator.mcanomalyarchives.client.renderer;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.resources.ResourceLocation;
import net.mcreator.mcanomalyarchives.anomaly.world.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.joml.Matrix4f;

/** Opaque three-dimensional event horizon, hot accretion disc and bent light arcs. */
@EventBusSubscriber(modid="mcanomalyarchives",value=Dist.CLIENT)
public final class WorldGateRenderer extends EntityRenderer<WorldGateEntity> {
    public WorldGateRenderer(EntityRendererProvider.Context context){super(context);shadowRadius=0;}
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers e){e.registerEntityRenderer(WorldRegistry.GATE.get(),WorldGateRenderer::new);}
    @Override public ResourceLocation getTextureLocation(WorldGateEntity e){return ResourceLocation.withDefaultNamespace("textures/misc/white.png");}
    @Override public void render(WorldGateEntity e,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light){
        float age=e.ready()?WorldRules.FORM_TICKS:Math.min(WorldRules.FORM_TICKS,e.age()+partial);
        float radius=e.ready()?.5f+(e.mergePulse()>0?1.1f*(float)Math.sin(Math.PI*Math.max(0,e.mergePulse()-partial)/24):0):WorldRules.radius(age),time=e.level().getGameTime()+partial;
        var v=buffers.getBuffer(RenderType.DEBUG_QUADS);
        pose.pushPose();pose.translate(0,.5,0);
        // The horizon is a real sphere from every angle, with a fully opaque black surface.
        sphere(v,pose.last().pose(),radius);
        pose.pushPose();pose.mulPose(entityRenderDispatcher.cameraOrientation());
        var m=pose.last().pose();
        ring(v,m,radius*1.025f,radius*1.025f,radius*1.004f,radius*1.004f,0,255,226,173,245);
        ring(v,m,radius*1.07f,radius*1.07f,radius*1.025f,radius*1.025f,0,235,137,71,75);
        if(!e.ready()||e.moving()||e.mergePulse()>0){
            // Light from the far side of the disc bent above and below the horizon.
            for(int i=0;i<4;i++)arc(v,m,radius*(1.12f+i*.025f),radius*(1.06f+i*.02f),radius*.014f,time*.2f+i*3,220,255,177-i*12,94,125-i*20);
        }
        pose.popPose();
        if(!e.ready()||e.moving()||e.mergePulse()>0){
            pose.pushPose();pose.mulPose(Axis.ZP.rotationDegrees(18));pose.mulPose(Axis.XP.rotationDegrees(90));m=pose.last().pose();
            for(int layer=0;layer<12;layer++){
                float r=radius*(1.12f+layer*.095f),width=radius*(layer<3?.045f:.019f);
                arc(v,m,r,r,width,time*(layer%2==0?.8f:-.6f)+layer*31,280-layer*7,255,Math.max(85,230-layer*12),Math.max(25,170-layer*14),Math.max(25,210-layer*15));
            }
            // Long, inward-curving dust streamers make the scale readable against the terrain.
            for(int stream=0;stream<9;stream++)for(int part=0;part<15;part++){
                float f=part/15f,r=radius*(2.6f-f*1.38f),angle=stream*40+f*f*100-time*.65f;
                arc(v,m,r,r,radius*.009f,angle,4,193,149,119,(int)(80*f));
            }
            pose.popPose();
        }
        pose.popPose();
        if(!e.ready()){
            pose.pushPose();pose.translate(0,.08,0);pose.mulPose(Axis.XP.rotationDegrees(90));
            // Visible warning boundary; its reach is established before any block is moved.
            float pulse=.65f+.35f*(float)Math.sin(age*.10f+age*age*.0006f);
            if(age<WorldRules.WARNING)ring(v,pose.last().pose(),64,64,63.86f,63.86f,0,237,178,111,(int)(155*pulse));
            if(age>=WorldRules.WARNING+WorldRules.EXPAND+WorldRules.HOLD){
                float f=(age-WorldRules.WARNING-WorldRules.EXPAND-WorldRules.HOLD)/WorldRules.CONTRACT,r=64+f*40;
                ring(v,pose.last().pose(),r,r,r-.4f,r-.4f,0,240,209,157,(int)(180*(1-f)));
            }
            pose.popPose();
        }
    }
    public static void sphere(VertexConsumer v,Matrix4f m,float radius){
        int lat=24,lon=48;
        for(int y=0;y<lat;y++)for(int x=0;x<lon;x++){
            double a=-Math.PI/2+y*Math.PI/lat,b=-Math.PI/2+(y+1)*Math.PI/lat,c=x*Math.PI*2/lon,d=(x+1)*Math.PI*2/lon;
            point(v,m,radius,a,c);point(v,m,radius,a,d);point(v,m,radius,b,d);point(v,m,radius,b,c);
        }
    }
    private static void point(VertexConsumer v,Matrix4f m,float r,double latitude,double longitude){vertex(v,m,r*(float)(Math.cos(latitude)*Math.cos(longitude)),r*(float)Math.sin(latitude),r*(float)(Math.cos(latitude)*Math.sin(longitude)),0,0,0,255);}
    private static void arc(VertexConsumer v,Matrix4f m,float w,float h,float width,float start,float length,int red,int green,int blue,int alpha){
        int segments=Math.max(2,(int)(length/3));
        for(int i=0;i<segments;i++){
            double a=Math.toRadians(start+length*i/segments),b=Math.toRadians(start+length*(i+1)/segments);
            int opacity=(int)(alpha*Math.min(1,Math.min((i+1)/5f,(segments-i)/5f)));
            vertex(v,m,w*(float)Math.cos(a),h*(float)Math.sin(a),0,red,green,blue,opacity);
            vertex(v,m,w*(float)Math.cos(b),h*(float)Math.sin(b),0,red,green,blue,opacity);
            vertex(v,m,(w-width)*(float)Math.cos(b),(h-width)*(float)Math.sin(b),0,red,green,blue,opacity);
            vertex(v,m,(w-width)*(float)Math.cos(a),(h-width)*(float)Math.sin(a),0,red,green,blue,opacity);
        }
    }
    public static void quad(VertexConsumer v,Matrix4f m,float x1,float y1,float x2,float y2,float z,int r,int g,int b,int a){
        vertex(v,m,x1,y1,z,r,g,b,a);vertex(v,m,x2,y1,z,r,g,b,a);vertex(v,m,x2,y2,z,r,g,b,a);vertex(v,m,x1,y2,z,r,g,b,a);
    }
    public static void triangle(VertexConsumer v,Matrix4f m,float x1,float y1,float x2,float y2,float x3,float y3,float z,int r,int g,int b,int a){
        vertex(v,m,x1,y1,z,r,g,b,a);vertex(v,m,x2,y2,z,r,g,b,a);vertex(v,m,x3,y3,z,r,g,b,a);vertex(v,m,x3,y3,z,r,g,b,a);
    }
    public static void disk(VertexConsumer v,Matrix4f m,float x,float y,float z,float w,float h,int r,int g,int b,int a){
        for(int i=0;i<96;i++){double s=i*Math.PI*2/96,t=(i+1)*Math.PI*2/96;
            triangle(v,m,x,y,x+w*(float)Math.cos(s),y+h*(float)Math.sin(s),x+w*(float)Math.cos(t),y+h*(float)Math.sin(t),z,r,g,b,a);}
    }
    public static void ring(VertexConsumer v,Matrix4f m,float w,float h,float iw,float ih,float z,int r,int g,int b,int a){
        for(int i=0;i<96;i++){double s=i*Math.PI*2/96,t=(i+1)*Math.PI*2/96;
            vertex(v,m,w*(float)Math.cos(s),h*(float)Math.sin(s),z,r,g,b,a);
            vertex(v,m,w*(float)Math.cos(t),h*(float)Math.sin(t),z,r,g,b,a);
            vertex(v,m,iw*(float)Math.cos(t),ih*(float)Math.sin(t),z,r,g,b,a);
            vertex(v,m,iw*(float)Math.cos(s),ih*(float)Math.sin(s),z,r,g,b,a);}
    }
    private static void vertex(VertexConsumer v,Matrix4f m,float x,float y,float z,int r,int g,int b,int a){v.addVertex(m,x,y,z).setColor(r,g,b,a);}
}
