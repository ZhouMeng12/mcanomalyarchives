package net.mcreator.mcanomalyarchives.init;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.*;
import net.neoforged.bus.api.*;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;

/** All archive eggs remain in the archive tab/search, never the vanilla spawn-egg tab. */
@EventBusSubscriber(modid="mcanomalyarchives")
public final class ArchiveEggTabs {
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void tabs(BuildCreativeModeTabContentsEvent event){
        if(!event.getTabKey().equals(CreativeModeTabs.SPAWN_EGGS))return;
        for(var item:BuiltInRegistries.ITEM)if(item instanceof SpawnEggItem && BuiltInRegistries.ITEM.getKey(item).getNamespace().equals("mcanomalyarchives"))
            event.remove(new ItemStack(item),CreativeModeTab.TabVisibility.PARENT_TAB_ONLY);
    }
}
