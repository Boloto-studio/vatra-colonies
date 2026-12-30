package studio.boloto.vatracolonies.party;

import java.util.Iterator;
import java.util.UUID;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLLoadCompleteEvent;
import studio.boloto.vatracolonies.VatraColonies;

/** Members on the minimap and the world map, however far away they are. */
@Mod.EventBusSubscriber(modid = VatraColonies.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class PartyOnMap {
    private PartyOnMap() {}

    @SubscribeEvent
    public static void onReady(FMLLoadCompleteEvent event) {
        event.enqueueWork(() -> {
            if (ModList.get().isLoaded("xaerominimap")) Small.add();
            if (ModList.get().isLoaded("xaeroworldmap")) Big.add();
        });
    }

    private static ResourceKey<Level> world(PartyNews.Health place) {
        return ResourceKey.create(Registries.DIMENSION, place.world());
    }

    private static final class Small implements xaero.hud.minimap.player.tracker.system.IRenderedPlayerTracker<PartyNews.Health>,
            xaero.hud.minimap.player.tracker.system.ITrackedPlayerReader<PartyNews.Health> {
        static void add() {
            xaero.common.HudMod.INSTANCE.getPlayerTracker().register(VatraColonies.MOD_ID, new Small());
        }

        @Override
        public xaero.hud.minimap.player.tracker.system.ITrackedPlayerReader<PartyNews.Health> getReader() {
            return this;
        }

        @Override
        public Iterator<PartyNews.Health> getTrackedPlayerIterator() {
            return ClientParty.places().iterator();
        }

        @Override
        public UUID getId(PartyNews.Health place) {
            return place.id();
        }

        @Override
        public double getX(PartyNews.Health place) {
            return place.x();
        }

        @Override
        public double getY(PartyNews.Health place) {
            return place.y();
        }

        @Override
        public double getZ(PartyNews.Health place) {
            return place.z();
        }

        @Override
        public ResourceKey<Level> getDimension(PartyNews.Health place) {
            return world(place);
        }
    }

    private static final class Big implements xaero.map.radar.tracker.system.IPlayerTrackerSystem<PartyNews.Health>, xaero.map.radar.tracker.system.ITrackedPlayerReader<PartyNews.Health> {
        static void add() {
            xaero.map.WorldMap.playerTrackerSystemManager.register(VatraColonies.MOD_ID, new Big());
        }

        @Override
        public xaero.map.radar.tracker.system.ITrackedPlayerReader<PartyNews.Health> getReader() {
            return this;
        }

        @Override
        public Iterator<PartyNews.Health> getTrackedPlayerIterator() {
            return ClientParty.places().iterator();
        }

        @Override
        public UUID getId(PartyNews.Health place) {
            return place.id();
        }

        @Override
        public double getX(PartyNews.Health place) {
            return place.x();
        }

        @Override
        public double getY(PartyNews.Health place) {
            return place.y();
        }

        @Override
        public double getZ(PartyNews.Health place) {
            return place.z();
        }

        @Override
        public ResourceKey<Level> getDimension(PartyNews.Health place) {
            return world(place);
        }
    }
}
