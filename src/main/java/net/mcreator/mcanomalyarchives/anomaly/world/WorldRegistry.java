package net.mcreator.mcanomalyarchives.anomaly.world;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.*;
import net.neoforged.neoforge.registries.*;

public final class WorldRegistry {
    public static final DeferredRegister<EntityType<?>> ENTITIES=DeferredRegister.create(Registries.ENTITY_TYPE,"mcanomalyarchives");
    public static final DeferredHolder<EntityType<?>,EntityType<WorldGateEntity>> GATE=ENTITIES.register("named_world_gate",()->
        EntityType.Builder.<WorldGateEntity>of(WorldGateEntity::new,MobCategory.MISC).sized(1,1).fireImmune()
            .clientTrackingRange(24).updateInterval(1).build("mcanomalyarchives:named_world_gate"));
    private WorldRegistry(){}
}
