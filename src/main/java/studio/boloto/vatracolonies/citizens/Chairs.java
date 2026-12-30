package studio.boloto.vatracolonies.citizens;

import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.EntityMountEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import studio.boloto.vatracolonies.VatraColonies;

/** The furniture mod seats every creature that steps on a chair, for good: a worker would never get up again. Only players and pets may sit. */
@Mod.EventBusSubscriber(modid = VatraColonies.MOD_ID)
final class Chairs {
    private Chairs() {}

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onMount(EntityMountEvent event) {
        if (!event.isMounting() || event.getEntityMounting() instanceof Player || event.getEntityMounting() instanceof TamableAnimal || event.getEntityBeingMounted() == null) return;
        var chair = ForgeRegistries.ENTITY_TYPES.getKey(event.getEntityBeingMounted().getType());
        if (chair != null && chair.getNamespace().equals("valhelsia_furniture")) event.setCanceled(true);
    }
}
