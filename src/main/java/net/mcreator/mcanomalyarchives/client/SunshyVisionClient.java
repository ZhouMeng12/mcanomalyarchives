package net.mcreator.mcanomalyarchives.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.InteractionHand;
import net.mcreator.mcanomalyarchives.init.FieldAnomalies;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;

/** Photophobic shielding is cosmetic. Item actions always take priority. */
@EventBusSubscriber(modid="mcanomalyarchives",value=Dist.CLIENT)
public final class SunshyVisionClient {
    private static float raise,oldRaise,influence,oldInfluence;
    private static int actionGrace;
    private static java.util.UUID viewer;
    @SubscribeEvent public static void tick(ClientTickEvent.Post event){
        var mc=Minecraft.getInstance();var p=mc.player;
        if(p==null||mc.level==null||!p.isAlive()||p.isSpectator()||p.isCreative()) {reset();return;}
        if(!p.getUUID().equals(viewer)){reset();viewer=p.getUUID();}
        if(mc.isPaused())return;
        oldRaise=raise;oldInfluence=influence;
        var effect=p.getEffect(FieldAnomalies.INFECTION);
        boolean bright=mc.level.getMaxLocalRawBrightness(p.blockPosition())>=9;
        if(p.isUsingItem()||p.swinging||mc.options.keyAttack.isDown()||mc.options.keyUse.isDown())actionGrace=25;
        else if(actionGrace>0)actionGrace--;
        float target=effect==null?0:bright?.93f+Math.min(3,effect.getAmplifier())*.02f:.08f;
        if(effect!=null&&bright&&influence<.005f)BlinkClientHandler.playBlink();
        influence+= (target-influence)*.09f;
        boolean shielding=effect!=null&&bright&&actionGrace==0&&mc.screen==null&&!p.isSwimming()&&!p.isFallFlying();
        raise=net.minecraft.util.Mth.approach(raise,shielding?1:0,shielding?.075f:.2f);
    }
    public static float strength(float partial){return net.minecraft.util.Mth.lerp(partial,oldInfluence,influence);}
    public static float shielding(float partial){return net.minecraft.util.Mth.lerp(partial,oldRaise,raise);}
    public static boolean active(){var mc=Minecraft.getInstance();return mc.player!=null&&mc.player.isAlive()&&mc.options.getCameraType().isFirstPerson()&&mc.getCameraEntity()==mc.player&&mc.screen==null&&influence>.002f;}
    @SubscribeEvent public static void hands(RenderHandEvent event){
        var mc=Minecraft.getInstance();float amount=shielding(event.getPartialTick());
        if(!active()||amount<.01f||actionGrace>0||mc.player.isInvisible())return;
        var renderer=mc.getEntityRenderDispatcher().getRenderer(mc.player);
        if(!(renderer instanceof PlayerRenderer playerRenderer))return;
        event.setCanceled(true);
        if(event.getHand()!=InteractionHand.MAIN_HAND)return;
        var model=playerRenderer.getModel();
        float tremor=(float)Math.sin((mc.player.tickCount+event.getPartialTick())*1.7)*.003f;
        for(int side:new int[]{-1,1}){
            ModelPart arm=side==1?model.rightArm:model.leftArm;
            ModelPart sleeve=side==1?model.rightSleeve:model.leftSleeve;
            PoseStack pose=event.getPoseStack();pose.pushPose();
            pose.translate(side*(.2+.28*(1-amount)),.18-1.1*(1-amount)+tremor,-.72);
            pose.mulPose(Axis.ZP.rotationDegrees(-side*(135-20*(1-amount))));
            pose.scale(1,-1,1);pose.translate(-arm.x/16f,-(arm.y+10)/16f,-arm.z/16f);
            var buffer=event.getMultiBufferSource().getBuffer(RenderType.entityCutoutNoCull(mc.player.getSkin().texture()));
            renderPart(arm,pose,buffer,event.getPackedLight());
            var skinPart=side==1?net.minecraft.world.entity.player.PlayerModelPart.RIGHT_SLEEVE:net.minecraft.world.entity.player.PlayerModelPart.LEFT_SLEEVE;
            if(mc.player.isModelPartShown(skinPart))renderPart(sleeve,pose,buffer,event.getPackedLight());
            pose.popPose();
        }
    }
    private static void renderPart(ModelPart part,PoseStack pose,com.mojang.blaze3d.vertex.VertexConsumer buffer,int light){
        float x=part.xRot,y=part.yRot,z=part.zRot;part.xRot=part.yRot=part.zRot=0;
        try{part.render(pose,buffer,light,OverlayTexture.NO_OVERLAY,0xff303030);}
        finally{part.xRot=x;part.yRot=y;part.zRot=z;}
    }
    private static void reset(){raise=oldRaise=influence=oldInfluence=0;actionGrace=0;viewer=null;}
    private SunshyVisionClient(){}
}
