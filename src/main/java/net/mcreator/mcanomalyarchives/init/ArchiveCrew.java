package net.mcreator.mcanomalyarchives.init;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.mcreator.mcanomalyarchives.entity.ArchiveCrewEntity;
import net.neoforged.neoforge.registries.*;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;

@EventBusSubscriber(modid="mcanomalyarchives")
public final class ArchiveCrew {
    public static final DeferredRegister<EntityType<?>> ENTITIES=DeferredRegister.create(Registries.ENTITY_TYPE,"mcanomalyarchives");
    public static final DeferredRegister.Items ITEMS=DeferredRegister.createItems("mcanomalyarchives");
    public static final DeferredHolder<EntityType<?>,EntityType<ArchiveCrewEntity>> SUOER=entity("suoer"),JIELADE=entity("jielade"),WEIKEDUO=entity("weikeduo");
    public static final DeferredItem<Item> SUOER_EGG=egg("suoer",SUOER,0x525248,0xc5bca5),
        JIELADE_EGG=egg("jielade",JIELADE,0xc3b6a3,0x6c4930),WEIKEDUO_EGG=egg("weikeduo",WEIKEDUO,0x162039,0xf5ab29);
    private static DeferredHolder<EntityType<?>,EntityType<ArchiveCrewEntity>> entity(String id){
        return ENTITIES.register(id,()->EntityType.Builder.<ArchiveCrewEntity>of(ArchiveCrewEntity::new,MobCategory.CREATURE)
            .sized(.6f,1.8f).clientTrackingRange(64).updateInterval(3).build("mcanomalyarchives:"+id));
    }
    private static DeferredItem<Item> egg(String id,DeferredHolder<EntityType<?>,EntityType<ArchiveCrewEntity>> type,int primary,int secondary){
        return ITEMS.register(id+"_spawn_egg",()->new DeferredSpawnEggItem(type,primary,secondary,new Item.Properties()));
    }
    @SubscribeEvent public static void attributes(EntityAttributeCreationEvent e){
        for(var type:java.util.List.of(SUOER,JIELADE,WEIKEDUO))e.put(type.get(),ArchiveCrewEntity.attributes().build());
    }
    @SubscribeEvent public static void tabs(BuildCreativeModeTabContentsEvent e){
        if(e.getTab()==McanomalyarchivesModTabs.ANOMALY_ARCHIVES.get()){
            e.accept(SUOER_EGG.get());e.accept(JIELADE_EGG.get());e.accept(WEIKEDUO_EGG.get());
        }
    }
    private ArchiveCrew(){}
}
