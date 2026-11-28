package net.mcreator.mcanomalyarchives.client.renderer;

import java.util.List;
import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import net.minecraft.client.model.*;
import net.minecraft.client.model.geom.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.mcreator.mcanomalyarchives.init.*;
import net.mcreator.mcanomalyarchives.anomaly.bluehorse.BlueHorseEntity;
import net.mcreator.mcanomalyarchives.anomaly.poppy.PoppyCorpseEntity;
import net.mcreator.mcanomalyarchives.anomaly.sunshy.SunshyBlock;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;

@EventBusSubscriber(modid="mcanomalyarchives",value=Dist.CLIENT)
public final class FieldAnomalyRenderers {
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event){event.registerEntityRenderer(FieldAnomalies.BLUE_HORSE.get(),BlueRenderer::new);event.registerEntityRenderer(FieldAnomalies.POPPY_CORPSE.get(),CorpseRenderer::new);}
    @SubscribeEvent public static void blockColors(RegisterColorHandlersEvent.Block event){event.register((state,level,pos,tint)->0xffffff,FieldAnomalies.SUNSHY.get());}
    @SubscribeEvent public static void itemColors(RegisterColorHandlersEvent.Item event){event.register((stack,tint)->0xffffff,FieldAnomalies.SUNSHY_ITEM.get());event.register((stack,tint)->0x4869ed,FieldAnomalies.BLUE_MEAT.get());}
    private static final class TwinModel extends HorseModel<BlueHorseEntity> {
        private final ModelPart other;
        TwinModel(ModelPart root,ModelPart copy){super(root);other=copy.getChild("head_parts");}
        @Override public Iterable<ModelPart> headParts(){return List.of(headParts,other);}
        @Override public void prepareMobModel(BlueHorseEntity horse,float swing,float amount,float partial){
            super.prepareMobModel(horse,swing,amount,partial);headParts.x=-3.4f;other.copyFrom(headParts);other.x=3.4f;
            headParts.yRot-=.14f;other.yRot+=.14f+(float)Math.sin((horse.tickCount+partial)*.07)*.08f;
        }
        @Override public void setupAnim(BlueHorseEntity horse,float a,float b,float c,float d,float e){super.setupAnim(horse,a,b,c,d,e);
            for(String part:List.of("left_saddle_mouth","right_saddle_mouth","left_saddle_line","right_saddle_line","head_saddle","mouth_saddle_wrap"))other.getChild(part).visible=false;
        }
        @Override public void renderToBuffer(PoseStack pose,VertexConsumer vertices,int light,int overlay,int color){super.renderToBuffer(pose,vertices,light,overlay,net.minecraft.util.FastColor.ARGB32.multiply(color,0xff507de8));}
    }
    private static final class BlueRenderer extends MobRenderer<BlueHorseEntity,TwinModel>{
        BlueRenderer(EntityRendererProvider.Context context){super(context,new TwinModel(context.bakeLayer(ModelLayers.HORSE),context.bakeLayer(ModelLayers.HORSE)),.7f);}
        @Override public ResourceLocation getTextureLocation(BlueHorseEntity entity){return ResourceLocation.withDefaultNamespace("textures/entity/horse/horse_white.png");}
    }
    private static final class CorpseRenderer extends EntityRenderer<PoppyCorpseEntity>{
        private final HumanoidModel<LivingEntity> body;
        CorpseRenderer(EntityRendererProvider.Context context){super(context);body=new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER));shadowRadius=.6f;}
        @Override public ResourceLocation getTextureLocation(PoppyCorpseEntity corpse){var id=ResourceLocation.tryParse(corpse.skin());return id==null?ResourceLocation.withDefaultNamespace("textures/entity/player/wide/steve.png"):id;}
        @Override public void render(PoppyCorpseEntity corpse,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light){
            pose.pushPose();pose.translate(0,.22,0);pose.mulPose(Axis.YP.rotationDegrees(-yaw));pose.mulPose(Axis.XP.rotationDegrees(90));pose.scale(.8f,.8f,.8f);
            body.hat.visible=false;body.renderToBuffer(pose,buffers.getBuffer(RenderType.entityCutoutNoCull(getTextureLocation(corpse))),light,OverlayTexture.NO_OVERLAY,0xffb5b1b1);pose.popPose();
            pose.pushPose();pose.translate(-.22,.3,-.22);pose.scale(.45f,.45f,.45f);
            net.minecraft.client.Minecraft.getInstance().getBlockRenderer().renderSingleBlock(McanomalyarchivesModBlocks.CORN_POPPY.get().defaultBlockState(),pose,buffers,light,OverlayTexture.NO_OVERLAY);pose.popPose();
        }
    }
    private FieldAnomalyRenderers(){}
}
