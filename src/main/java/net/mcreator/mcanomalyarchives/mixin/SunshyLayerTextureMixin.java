package net.mcreator.mcanomalyarchives.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

/** Biome/profession clothes must darken with the villager's base body. */
@Mixin(RenderLayer.class)
public abstract class SunshyLayerTextureMixin {
    @ModifyVariable(method="renderColoredCutoutModel",at=@At("HEAD"),argsOnly=true)
    private static ResourceLocation sunshy$clothes(ResourceLocation texture,EntityModel<?> model,ResourceLocation original,PoseStack pose,MultiBufferSource buffers,int light,LivingEntity entity,int color){
        return net.mcreator.mcanomalyarchives.client.SunshyTextures.forEntity(texture,entity);
    }
}
