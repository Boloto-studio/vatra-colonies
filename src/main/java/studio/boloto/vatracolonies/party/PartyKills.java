package studio.boloto.vatracolonies.party;

import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import studio.boloto.vatracolonies.VatraColonies;

@Mod.EventBusSubscriber(modid = VatraColonies.MOD_ID)
final class PartyKills {
    private PartyKills() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        if (event.getSource().getEntity() instanceof ServerPlayer player && ModList.get().isLoaded("customnpcs")) PartyQuests.killed(player, event.getEntity());
    }
}
