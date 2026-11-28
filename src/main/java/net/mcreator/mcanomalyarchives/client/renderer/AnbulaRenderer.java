package net.mcreator.mcanomalyarchives.client.renderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.PlayerModel;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.mcreator.mcanomalyarchives.entity.AnbulaEntity;
import net.mcreator.mcanomalyarchives.entity.ai.AnbulaMotion;
/** One model for fighting, collapsing and recovery: no renderer swap or pose discontinuity.
 * TACZ's HumanoidModel mixin owns gun hold/aim; our poses only override explicit melee/faint actions. */
public class AnbulaRenderer extends HumanoidMobRenderer<AnbulaEntity, PlayerModel<AnbulaEntity>> {
    private static final ResourceLocation TEXTURE=ResourceLocation.parse("mcanomalyarchives:textures/entities/111.png");
    public AnbulaRenderer(EntityRendererProvider.Context context) { super(context,new AnimatedModel(context.bakeLayer(ModelLayers.PLAYER_SLIM)),.5f); }
    @Override public ResourceLocation getTextureLocation(AnbulaEntity e) { return TEXTURE; }
    @Override protected void setupRotations(AnbulaEntity e,PoseStack stack,float age,float yaw,float partial,float scale) {
        super.setupRotations(e,stack,age,yaw,partial,scale);
        float prone=AnbulaMotion.sample(e.combatAction(),e.actionAge(partial)).prone();
        if(prone>0) { stack.translate(0,.18*prone,0); stack.mulPose(Axis.XP.rotationDegrees(90*prone)); }
    }
    private static final class AnimatedModel extends PlayerModel<AnbulaEntity> {
        private final ModelPart root;
        AnimatedModel(ModelPart root) { super(root,true); this.root=root; }
        @Override public void setupAnim(AnbulaEntity e,float swing,float amount,float age,float yaw,float pitch) {
            root.getAllParts().forEach(ModelPart::resetPose);
            rightArmPose=leftArmPose=net.minecraft.client.model.HumanoidModel.ArmPose.EMPTY;
            boolean rightMain=e.getMainArm()==net.minecraft.world.entity.HumanoidArm.RIGHT;
            if(!e.getMainHandItem().isEmpty()) {
                if(rightMain) rightArmPose=net.minecraft.client.model.HumanoidModel.ArmPose.ITEM;
                else leftArmPose=net.minecraft.client.model.HumanoidModel.ArmPose.ITEM;
            }
            if(e.getOffhandItem().getItem() instanceof net.minecraft.world.item.ShieldItem) {
                var shieldPose=e.isUsingItem() && e.getUsedItemHand()==net.minecraft.world.InteractionHand.OFF_HAND
                    ?net.minecraft.client.model.HumanoidModel.ArmPose.BLOCK:net.minecraft.client.model.HumanoidModel.ArmPose.ITEM;
                if(rightMain) leftArmPose=shieldPose; else rightArmPose=shieldPose;
            }
            float vanillaAttack=attackTime;
            if(e.combatAction()>=1 && e.combatAction()<=3) attackTime=0;
            super.setupAnim(e,swing,amount,age,yaw,pitch);
            attackTime=vanillaAttack;
            int action=e.combatAction();
            boolean gun=net.mcreator.mcanomalyarchives.compat.TaczCompat.isGun(e.getMainHandItem());
            // Reapply TACZ AFTER PlayerModel finishes: slim-arm positioning must not overwrite gun poses.
            if(gun && !e.isFaint()) AnbulaGunPose.apply(e,rightArm,leftArm,body,head);
            if(action!=0) {
                var p=AnbulaMotion.sample(action,e.actionAge(age-e.tickCount));
                int hand=net.mcreator.mcanomalyarchives.entity.ai.AnbulaPoseRig.handedness(e.getMainArm()==net.minecraft.world.entity.HumanoidArm.LEFT);
                float twist=p.twist()*hand;
                if(!gun && (action<=3 || action>=7)) {
                    ModelPart attack=hand==1?rightArm:leftArm, support=hand==1?leftArm:rightArm;
                    attack.xRot=p.arm(); attack.yRot=0; attack.zRot=p.armRoll()*hand;
                    if(action<=3 && e.getMainHandItem().isEmpty()) { attack.xRot*=.65f; attack.zRot*=.25f; }
                    support.xRot=-p.arm()*.25f; support.yRot=0; support.zRot=-p.armRoll()*.5f*hand;
                }
                // Body, shoulders and head share one pelvis pivot. Leg roots follow the pelvis height.
                transform(body,p.lean(),twist,p.crouch());
                transform(head,p.lean(),twist,p.crouch());
                transform(rightArm,p.lean(),twist,p.crouch());
                transform(leftArm,p.lean(),twist,p.crouch());
                body.xRot=p.lean(); body.yRot=twist; body.zRot=0;
                rightArm.xRot+=p.lean(); leftArm.xRot+=p.lean();
                rightArm.yRot+=twist; leftArm.yRot+=twist;
                rightLeg.y+=p.crouch(); leftLeg.y+=p.crouch();
                rightLeg.xRot+=p.crouch()*.12f; leftLeg.xRot-=p.crouch()*.12f;
                if(e.isFaint()) {
                    rightLeg.xRot=p.crouch()*.12f; leftLeg.xRot=-p.crouch()*.12f;
                    head.xRot=0; head.yRot=.65f*p.prone(); head.zRot=.12f*p.prone();
                }
            }
            hat.copyFrom(head); jacket.copyFrom(body); rightSleeve.copyFrom(rightArm); leftSleeve.copyFrom(leftArm);
            rightPants.copyFrom(rightLeg); leftPants.copyFrom(leftLeg);
        }
        private void transform(ModelPart part,float lean,float twist,float crouch) {
            var p=net.mcreator.mcanomalyarchives.entity.ai.AnbulaPoseRig.aroundHip(part.x,part.y,part.z,lean,twist,crouch);
            part.setPos(p.x(),p.y(),p.z());
        }
    }
}
