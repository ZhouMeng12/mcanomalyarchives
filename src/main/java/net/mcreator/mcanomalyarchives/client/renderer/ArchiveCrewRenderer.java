package net.mcreator.mcanomalyarchives.client.renderer;

import net.minecraft.client.model.*;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.BuiltInRegistries;
import net.mcreator.mcanomalyarchives.entity.ArchiveCrewEntity;
import net.mcreator.mcanomalyarchives.init.ArchiveCrew;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid="mcanomalyarchives",value=Dist.CLIENT)
public final class ArchiveCrewRenderer extends HumanoidMobRenderer<ArchiveCrewEntity,PlayerModel<ArchiveCrewEntity>> {
    public ArchiveCrewRenderer(EntityRendererProvider.Context c){
        super(c,new PlayerModel<>(c.bakeLayer(ModelLayers.PLAYER_SLIM),true),.5f);
        addLayer(new HumanoidArmorLayer<>(this,new HumanoidModel<>(c.bakeLayer(ModelLayers.PLAYER_SLIM_INNER_ARMOR)),
            new HumanoidModel<>(c.bakeLayer(ModelLayers.PLAYER_SLIM_OUTER_ARMOR)),c.getModelManager()));
    }
    @Override public ResourceLocation getTextureLocation(ArchiveCrewEntity e){
        return ResourceLocation.fromNamespaceAndPath("mcanomalyarchives","textures/entities/"+BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getPath()+".png");
    }
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers e){
        e.registerEntityRenderer(ArchiveCrew.SUOER.get(),ArchiveCrewRenderer::new);
        e.registerEntityRenderer(ArchiveCrew.JIELADE.get(),ArchiveCrewRenderer::new);
        e.registerEntityRenderer(ArchiveCrew.WEIKEDUO.get(),ArchiveCrewRenderer::new);
    }
}
