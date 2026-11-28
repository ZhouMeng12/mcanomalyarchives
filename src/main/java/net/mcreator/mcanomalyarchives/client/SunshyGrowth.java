package net.mcreator.mcanomalyarchives.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.*;
import net.minecraft.client.model.geom.*;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/** Late-stage angular offshoots follow the deformed leg joints, rather than floating beside the body. */
public final class SunshyGrowth {
    private static final ModelPart LEFT=build(1),RIGHT=build(-1);
    private static ModelPart build(int side){
        var mesh=new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("growth",CubeListBuilder.create().texOffs(0,0)
            .addBox(side>0?1:-6,2,-1,5,1.4f,2)
            .addBox(side>0?3:-5,1,-1,2,2.4f,2)
            .addBox(-1,6,1,2,1.3f,4)
            .addBox(side>0?1:-5,9,-1,4,1.2f,2),PartPose.ZERO);
        return LayerDefinition.create(mesh,16,16).bakeRoot();
    }
    public static void render(EntityModel<?> model,PoseStack pose,MultiBufferSource buffers,int light){
        if(model instanceof HumanoidModel<?> human){part(human.leftLeg,LEFT,pose,buffers,light);part(human.rightLeg,RIGHT,pose,buffers,light);}
        else if(model instanceof VillagerModel<?> villager){part(villager.root().getChild("left_leg"),LEFT,pose,buffers,light);part(villager.root().getChild("right_leg"),RIGHT,pose,buffers,light);}
    }
    private static void part(ModelPart leg,ModelPart leaves,PoseStack pose,MultiBufferSource buffers,int light){
        pose.pushPose();leg.translateAndRotate(pose);
        leaves.render(pose,buffers.getBuffer(RenderType.entityCutoutNoCull(ResourceLocation.withDefaultNamespace("textures/block/black_concrete.png"))),light,OverlayTexture.NO_OVERLAY,0xff6b6d48);
        pose.popPose();
    }
    private SunshyGrowth(){}
}
