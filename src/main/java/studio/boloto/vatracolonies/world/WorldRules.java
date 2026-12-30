package studio.boloto.vatracolonies.world;

import net.minecraft.world.level.GameRules;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import studio.boloto.vatracolonies.VatraColonies;

/** Game rules that hold in every world, also in old ones: set again at each start. */
@Mod.EventBusSubscriber(modid = VatraColonies.MOD_ID)
public final class WorldRules {
    private WorldRules() {}

    /** Two buckets don't make an endless spring: Create's steam engines need a pipe to a river, a lake or the sea. */
    @SubscribeEvent
    public static void onStart(ServerStartedEvent event) {
        if (WorldConfig.NO_ENDLESS_WATER.get()) event.getServer().getGameRules().getRule(GameRules.RULE_WATER_SOURCE_CONVERSION).set(false, event.getServer());
        if (WorldConfig.SOLDIERS_LOAD_NO_LAND.get() && ModList.get().isLoaded("recruits")) Soldiers.loadNoLand();
    }

    private static final class Soldiers {
        /** Recruits' leaders and workers would keep the nine chunks around them loaded for ever, and workers would work with nobody near. */
        static void loadNoLand() {
            com.talhanation.recruits.config.RecruitsServerConfig.RecruitsChunkLoading.set(false);
        }
    }
}
