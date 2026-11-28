package net.mcreator.mcanomalyarchives.client;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.world.entity.LivingEntity;
import net.mcreator.mcanomalyarchives.init.FieldAnomalies;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;

/** Separate from cloud whitening: keep muted skin/clothing colour, progressively darken it. */
@EventBusSubscriber(modid="mcanomalyarchives",value=Dist.CLIENT,bus=EventBusSubscriber.Bus.MOD)
public final class SunshyTextures {
    private record Key(ResourceLocation original,int stage){}
    private static final java.util.LinkedHashMap<Key,ResourceLocation> CACHE=new java.util.LinkedHashMap<>(32,.75f,true);
    @SubscribeEvent public static void reload(RegisterClientReloadListenersEvent event){
        event.registerReloadListener((ResourceManagerReloadListener)manager->clear());
    }
    private static void clear(){var textures=Minecraft.getInstance().getTextureManager();CACHE.values().forEach(textures::release);CACHE.clear();}
    public static ResourceLocation forEntity(ResourceLocation original,LivingEntity entity){
        var effect=entity.getEffect(FieldAnomalies.INFECTION);if(effect==null)return original;
        var key=new Key(original,Math.min(3,effect.getAmplifier()));
        var cached=CACHE.get(key);if(cached!=null)return cached;
        var mc=Minecraft.getInstance();
        try{
            var resource=mc.getResourceManager().getResource(original);if(resource.isEmpty())return original;
            NativeImage image;try(var in=resource.get().open()){image=NativeImage.read(in);}
            float brightness=.82f-.12f*key.stage();
            for(int y=0;y<image.getHeight();y++)for(int x=0;x<image.getWidth();x++){
                int pixel=image.getPixelRGBA(x,y),r=pixel&255,g=(pixel>>>8)&255,b=(pixel>>>16)&255;
                float grey=r*.299f+g*.587f+b*.114f;
                r=(int)((r*.7f+grey*.3f)*brightness);g=(int)((g*.7f+grey*.3f)*brightness);b=(int)((b*.7f+grey*.3f)*brightness);
                image.setPixelRGBA(x,y,(pixel&0xff000000)|(b<<16)|(g<<8)|r);
            }
            var dynamic=new DynamicTexture(image);
            var id=mc.getTextureManager().register("sunshy/"+key.stage()+"/"+original.getNamespace()+"/"+original.getPath(),dynamic);
            CACHE.put(key,id);
            while(CACHE.size()>128){var oldest=CACHE.entrySet().iterator();var entry=oldest.next();mc.getTextureManager().release(entry.getValue());oldest.remove();}
            return id;
        }catch(Exception ignored){return original;}
    }
    private SunshyTextures(){}
}
