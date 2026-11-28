package net.mcreator.mcanomalyarchives.event;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.mcreator.mcanomalyarchives.entity.AnbulaEntity;
@EventBusSubscriber
public final class AnbulaLastStandHandler {
    /** Pre is after armor/resistance but BEFORE absorption: include absorption in the cap. */
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void damage(LivingDamageEvent.Pre event) {
        if(event.getEntity() instanceof AnbulaEntity actor && !actor.level().isClientSide())
            event.setNewDamage(actor.protectLastStand(event.getNewDamage()));
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void afterDamage(LivingDamageEvent.Post event) {
        if(event.getEntity() instanceof AnbulaEntity actor && !actor.level().isClientSide())
            actor.completeLastStandHealth();
    }

}
