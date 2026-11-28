package net.mcreator.mcanomalyarchives.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import net.mcreator.mcanomalyarchives.init.FieldAnomalies;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Deform only inside this entity's own pushed transform, including the local player's third-person body. */
@Mixin(LivingEntityRenderer.class)
public abstract class SunshyBodyMixin {
    @Inject(method="render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",at=@At(value="INVOKE",target="Lcom/mojang/blaze3d/vertex/PoseStack;pushPose()V",shift=At.Shift.AFTER,ordinal=0))
    private void sunshy$body(LivingEntity entity,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light,CallbackInfo ci){
        var effect=entity.getEffect(FieldAnomalies.INFECTION);if(effect==null||entity.isSleeping()||entity.isPassenger()||entity.isBaby())return;
        var model=((LivingEntityRenderer<?,?>)(Object)this).getModel();
        if(model instanceof net.minecraft.client.model.HumanoidModel<?>||model instanceof net.minecraft.client.model.VillagerModel<?>)
            pose.translate(0,net.mcreator.mcanomalyarchives.anomaly.sunshy.SunshyBodyShape.at(effect.getAmplifier()).footLift(),0);
    }

    @org.spongepowered.asm.mixin.Unique
    private final java.util.Map<net.minecraft.client.model.geom.ModelPart,float[]> sunshy$saved=new java.util.IdentityHashMap<>();

    @Inject(method="render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",at=@At(value="INVOKE",target="Lnet/minecraft/client/model/EntityModel;setupAnim(Lnet/minecraft/world/entity/Entity;FFFFF)V",shift=At.Shift.AFTER))
    private void sunshy$rigid(LivingEntity entity,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light,CallbackInfo ci){
        sunshy$restore();
        var effect=entity.getEffect(FieldAnomalies.INFECTION);
        if(effect==null||effect.getAmplifier()<1||entity.isSleeping()||entity.isPassenger()||entity.isBaby())return;
        float severity=Math.min(3,effect.getAmplifier())/3f;
        var shape=net.mcreator.mcanomalyarchives.anomaly.sunshy.SunshyBodyShape.at(effect.getAmplifier());
        var model=((LivingEntityRenderer<?,?>)(Object)this).getModel();
        if(model instanceof net.minecraft.client.model.HumanoidModel<?> human){
            sunshy$shape(human.body,shape.torsoWidth(),shape.torsoLength(),shape.torsoWidth(),1,1);
            sunshy$shape(human.rightArm,shape.limbWidth(),shape.armLength(),shape.limbWidth(),shape.torsoWidth(),shape.torsoLength());
            sunshy$shape(human.leftArm,shape.limbWidth(),shape.armLength(),shape.limbWidth(),shape.torsoWidth(),shape.torsoLength());
            sunshy$shape(human.rightLeg,shape.limbWidth(),shape.legLength(),shape.limbWidth(),shape.torsoWidth(),shape.torsoLength());
            sunshy$shape(human.leftLeg,shape.limbWidth(),shape.legLength(),shape.limbWidth(),shape.torsoWidth(),shape.torsoLength());
            sunshy$part(human.head,severity,0);sunshy$part(human.hat,severity,0);
            sunshy$part(human.rightArm,severity,1);sunshy$part(human.leftArm,severity,1);
            sunshy$part(human.rightLeg,severity,2);sunshy$part(human.leftLeg,severity,2);
            if(entity.level().getMaxLocalRawBrightness(entity.blockPosition())>=9&&!entity.isUsingItem()&&!entity.swinging){
                human.rightArm.xRot=-2.1f;human.leftArm.xRot=-2.1f;
                human.rightArm.yRot=-.3f;human.leftArm.yRot=.3f;
                human.rightArm.zRot=.4f;human.leftArm.zRot=-.4f;
            }
            if(human instanceof net.minecraft.client.model.PlayerModel<?> player){
                sunshy$copy(player.rightSleeve,human.rightArm);sunshy$copy(player.leftSleeve,human.leftArm);
                sunshy$copy(player.rightPants,human.rightLeg);sunshy$copy(player.leftPants,human.leftLeg);sunshy$copy(player.jacket,human.body);
            }
        }else if(model instanceof net.minecraft.client.model.VillagerModel<?> villager){
            sunshy$shape(villager.root().getChild("body"),shape.torsoWidth(),shape.torsoLength(),shape.torsoWidth(),1,1);
            for(String name:java.util.List.of("right_leg","left_leg"))sunshy$shape(villager.root().getChild(name),shape.limbWidth(),shape.legLength(),shape.limbWidth(),shape.torsoWidth(),shape.torsoLength());
            sunshy$shape(villager.root().getChild("arms"),shape.torsoWidth(),shape.armLength(),shape.torsoWidth(),1,shape.torsoLength());
            sunshy$part(villager.getHead(),severity,0);
            sunshy$part(villager.root().getChild("right_leg"),severity,2);
            sunshy$part(villager.root().getChild("left_leg"),severity,2);
            if(entity.level().getMaxLocalRawBrightness(entity.blockPosition())>=9){
                var arms=villager.root().getChild("arms");sunshy$part(arms,severity,1);arms.xRot=-1.85f;
            }
        }
        if(effect.getAmplifier()>=3&&!entity.isInvisible())net.mcreator.mcanomalyarchives.client.SunshyGrowth.render(model,pose,buffers,light);
    }
    @org.spongepowered.asm.mixin.Unique
    private void sunshy$part(net.minecraft.client.model.geom.ModelPart part,float severity,int kind){
        sunshy$remember(part);
        if(kind==0){part.xRot=part.xRot*(1-severity*.7f)+.3f*severity;part.yRot=part.yRot*(1-severity*.6f)+.45f*severity;}
        else{part.xRot*=1-severity*.84f;if(kind==1){part.xRot+=.12f*severity;part.zRot*=1-severity*.8f;}}
    }
    @org.spongepowered.asm.mixin.Unique
    private void sunshy$restore(){sunshy$saved.forEach((part,r)->{part.xRot=r[0];part.yRot=r[1];part.zRot=r[2];part.x=r[3];part.y=r[4];part.z=r[5];part.xScale=r[6];part.yScale=r[7];part.zScale=r[8];});sunshy$saved.clear();}
    @org.spongepowered.asm.mixin.Unique
    private void sunshy$remember(net.minecraft.client.model.geom.ModelPart p){sunshy$saved.putIfAbsent(p,new float[]{p.xRot,p.yRot,p.zRot,p.x,p.y,p.z,p.xScale,p.yScale,p.zScale});}
    @org.spongepowered.asm.mixin.Unique
    private void sunshy$shape(net.minecraft.client.model.geom.ModelPart p,float x,float y,float z,float moveX,float moveY){sunshy$remember(p);p.xScale*=x;p.yScale*=y;p.zScale*=z;p.x*=moveX;p.y*=moveY;}
    @org.spongepowered.asm.mixin.Unique
    private void sunshy$copy(net.minecraft.client.model.geom.ModelPart layer,net.minecraft.client.model.geom.ModelPart base){sunshy$remember(layer);layer.copyFrom(base);}
    // Model instances are shared: restore after all layers to avoid infecting the next rendered NPC.
    @Inject(method="render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",at=@At("RETURN"))
    private void sunshy$after(LivingEntity entity,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light,CallbackInfo ci){sunshy$restore();}
}
