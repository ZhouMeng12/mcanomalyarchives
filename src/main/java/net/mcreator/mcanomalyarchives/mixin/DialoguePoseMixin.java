package net.mcreator.mcanomalyarchives.mixin;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.LivingEntity;
import net.mcreator.mcanomalyarchives.entity.ControllableMonster;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HumanoidModel.class)
public abstract class DialoguePoseMixin {
    @Inject(method="setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V",at=@At("TAIL"))
    private void conversation$pose(LivingEntity entity,float limb,float amount,float age,float yaw,float pitch,CallbackInfo ci){
        if(!(entity instanceof ControllableMonster actor))return;
        var model=(HumanoidModel<?>)(Object)this;
        // Vanilla does not reset these two roll channels every frame.
        model.head.zRot=0;model.body.zRot=0;
        if(actor.dialoguePose()==0){model.hat.copyFrom(model.head);return;}
        float t=(actor.level().getGameTime()-actor.dialoguePoseStart())+(age-entity.tickCount);
        float fade=Math.min(1,Math.max(0,t/6));
        model.leftLeg.xRot*=1-fade;model.rightLeg.xRot*=1-fade;
        var pose=net.mcreator.mcanomalyarchives.dialogue.DialogueMotion.sample(actor.dialoguePose(),t);
        model.head.xRot+=pose.headPitch();model.head.yRot+=pose.headYaw();model.head.zRot=pose.headRoll();
        model.body.zRot=pose.bodyRoll();
        model.rightArm.xRot+=pose.rightPitch();model.rightArm.zRot+=pose.rightRoll();
        model.leftArm.xRot+=pose.leftPitch();model.leftArm.zRot+=pose.leftRoll();
        // Small continuous breathing, independent of dialogue advancement; no repeated waving.
        float breath=(float)Math.sin(age*.075f)*.012f*fade;
        model.rightArm.zRot+=breath;model.leftArm.zRot-=breath;
        model.hat.copyFrom(model.head);
    }
}
