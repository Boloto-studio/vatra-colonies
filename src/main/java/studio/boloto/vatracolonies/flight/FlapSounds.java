package studio.boloto.vatracolonies.flight;

import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.event.PlayLevelSoundEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import studio.boloto.vatracolonies.VatraColonies;

/** Ice and Fire sends a flap every second or so, also in a glide. Now every player's game makes the sound when the wings really go down, see Trails.beat. */
@Mod.EventBusSubscriber(modid = VatraColonies.MOD_ID)
public final class FlapSounds {
    private FlapSounds() {}

    @SubscribeEvent
    public static void onSound(PlayLevelSoundEvent.AtEntity event) {
        if (event.getSound() == null || !(event.getEntity() instanceof FlyingBody) || !(event.getEntity() instanceof LivingEntity mount) || !FlightConfig.on()) return;
        String name = event.getSound().value().getLocation().getPath();
        if ((name.equals("entity.ender_dragon.flap") || name.equals("dragon_flight")) && Flights.inAir(mount)) event.setCanceled(true);
    }
}
