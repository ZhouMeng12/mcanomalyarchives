package net.mcreator.mcanomalyarchives.mixin;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.resources.metadata.animation.FrameSize;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceMetadata;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Desaturate only dedicated active-plant sprites before mipmaps are built. Alpha is untouched. */
@Mixin(SpriteContents.class)
public class SunshyPlantPaletteMixin {
    @Inject(method="<init>",at=@At("TAIL"))
    private void sunshy$charcoal(ResourceLocation id,FrameSize size,NativeImage image,ResourceMetadata metadata,CallbackInfo ci){
        if(!id.getNamespace().equals("mcanomalyarchives")||!id.getPath().startsWith("block/sunshy_"))return;
        for(int y=0;y<image.getHeight();y++)for(int x=0;x<image.getWidth();x++){
            int p=image.getPixelRGBA(x,y);
            int gray=Math.round(((p&255)*.299f+((p>>>8)&255)*.587f+((p>>>16)&255)*.114f)*.30f);
            image.setPixelRGBA(x,y,(p&0xff000000)|(gray<<16)|(gray<<8)|gray);
        }
    }
}
