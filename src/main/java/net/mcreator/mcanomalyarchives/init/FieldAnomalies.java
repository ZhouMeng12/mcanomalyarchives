package net.mcreator.mcanomalyarchives.init;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.mcreator.mcanomalyarchives.anomaly.sunshy.*;
import net.mcreator.mcanomalyarchives.anomaly.bluehorse.BlueHorseEntity;
import net.mcreator.mcanomalyarchives.anomaly.poppy.PoppyCorpseEntity;
import net.neoforged.neoforge.registries.*;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;

@EventBusSubscriber(modid="mcanomalyarchives")
public final class FieldAnomalies {
    public static final DeferredRegister.Blocks BLOCKS=DeferredRegister.createBlocks("mcanomalyarchives");
    public static final DeferredRegister.Items ITEMS=DeferredRegister.createItems("mcanomalyarchives");
    public static final DeferredRegister<EntityType<?>> ENTITIES=DeferredRegister.create(Registries.ENTITY_TYPE,"mcanomalyarchives");
    public static final DeferredRegister<BlockEntityType<?>> TILES=DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE,"mcanomalyarchives");
    public static final DeferredRegister<MobEffect> EFFECTS=DeferredRegister.create(Registries.MOB_EFFECT,"mcanomalyarchives");
    public static final DeferredBlock<SunshyBlock> SUNSHY=BLOCKS.register("sunshy",()->new SunshyBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.SUNFLOWER).strength(-1,3600000).noLootTable()));
    public static final DeferredItem<Item> SUNSHY_ITEM=ITEMS.register("sunshy",()->new DoubleHighBlockItem(SUNSHY.get(),new Item.Properties().fireResistant()));
    public static final DeferredHolder<BlockEntityType<?>,BlockEntityType<SunshyBlockEntity>> SUNSHY_TILE=TILES.register("sunshy",()->BlockEntityType.Builder.of(SunshyBlockEntity::new,SUNSHY.get()).build(null));
    public static final DeferredHolder<MobEffect,MobEffect> INFECTION=EFFECTS.register("sunshy_infection",()->new MobEffect(MobEffectCategory.HARMFUL,0x554333){});
    public static final DeferredHolder<EntityType<?>,EntityType<BlueHorseEntity>> BLUE_HORSE=ENTITIES.register("blue_horse",()->EntityType.Builder.<BlueHorseEntity>of(BlueHorseEntity::new,MobCategory.CREATURE).sized(1.4f,1.6f).clientTrackingRange(10).build("mcanomalyarchives:blue_horse"));
    public static final DeferredHolder<EntityType<?>,EntityType<PoppyCorpseEntity>> POPPY_CORPSE=ENTITIES.register("poppy_corpse",()->EntityType.Builder.<PoppyCorpseEntity>of(PoppyCorpseEntity::new,MobCategory.MISC).sized(1.8f,.4f).fireImmune().clientTrackingRange(10).build("mcanomalyarchives:poppy_corpse"));
    public static final DeferredItem<Item> BLUE_HORSE_EGG=ITEMS.register("blue_horse_spawn_egg",()->new DeferredSpawnEggItem(BLUE_HORSE,0x203cce,0x95d7fc,new Item.Properties()));
    public static final DeferredItem<Item> BLUE_MEAT=ITEMS.register("blue_horse_meat",()->new Item(new Item.Properties().food(new FoodProperties.Builder().nutrition(5).saturationModifier(.6f).build())));
    @SubscribeEvent public static void attributes(EntityAttributeCreationEvent event){event.put(BLUE_HORSE.get(),BlueHorseEntity.attributes().build());}
    @SubscribeEvent public static void tabs(BuildCreativeModeTabContentsEvent event){if(event.getTab()==McanomalyarchivesModTabs.ANOMALY_ARCHIVES.get()){event.accept(SUNSHY_ITEM.get());event.accept(BLUE_HORSE_EGG.get());event.accept(BLUE_MEAT.get());}}
    public static void register(net.neoforged.bus.api.IEventBus bus){BLOCKS.register(bus);ITEMS.register(bus);ENTITIES.register(bus);TILES.register(bus);EFFECTS.register(bus);}
    private FieldAnomalies(){}
}
