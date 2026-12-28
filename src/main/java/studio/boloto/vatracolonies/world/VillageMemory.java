package studio.boloto.vatracolonies.world;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** How much each player took from each village of one dimension. Saved in data/vatracolonies_villages.dat. */
final class VillageMemory extends SavedData {
    private record Taken(double things, long when) {}

    private final Map<UUID, Map<Long, Taken>> players = new HashMap<>();

    static VillageMemory of(final ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(VillageMemory::load, VillageMemory::new, "vatracolonies_villages");
    }

    /** Adds to what the village remembers and returns the new amount. */
    double add(final UUID player, final long village, final int things, final long now, final double forgetTicks) {
        final Map<Long, Taken> villages = players.computeIfAbsent(player, key -> new HashMap<>());
        villages.values().removeIf(taken -> taken.things - (now - taken.when) / forgetTicks <= 0);
        final Taken before = villages.get(village);
        final double sum = things + (before == null ? 0 : before.things - (now - before.when) / forgetTicks);
        villages.put(village, new Taken(sum, now));
        setDirty();
        return sum;
    }

    private static VillageMemory load(final CompoundTag tag) {
        final VillageMemory memory = new VillageMemory();
        for (final String player : tag.getAllKeys()) {
            final CompoundTag villages = tag.getCompound(player);
            final Map<Long, Taken> map = new HashMap<>();
            for (final String village : villages.getAllKeys()) {
                final CompoundTag taken = villages.getCompound(village);
                map.put(Long.parseLong(village), new Taken(taken.getDouble("things"), taken.getLong("when")));
            }
            memory.players.put(UUID.fromString(player), map);
        }
        return memory;
    }

    @Override
    public CompoundTag save(final CompoundTag tag) {
        players.forEach((player, map) -> {
            final CompoundTag villages = new CompoundTag();
            map.forEach((village, taken) -> {
                final CompoundTag one = new CompoundTag();
                one.putDouble("things", taken.things);
                one.putLong("when", taken.when);
                villages.put(Long.toString(village), one);
            });
            tag.put(player.toString(), villages);
        });
        return tag;
    }
}
