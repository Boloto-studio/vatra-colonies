package studio.boloto.vatracolonies.world;

import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.BaseSpawner;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;

/** What BaseSpawnerMixin adds to every spawner. */
public interface FiniteSpawner {
    String LEFT = "VatraSpawnsLeft";
    String ENDLESS = "VatraEndless";

    /** Has made all its creatures. */
    boolean vatra$isOut();

    /** The spawner at this place, or null if there is none or its block isn't one of the game's own spawners. */
    static FiniteSpawner at(final BlockGetter level, final BlockPos pos) {
        if (!(level.getBlockEntity(pos) instanceof SpawnerBlockEntity block)) return null;
        final BaseSpawner spawner = block.getSpawner();
        return (FiniteSpawner) spawner;
    }

    static boolean enabled() {
        return WorldConfig.FINITE_SPAWNERS.get();
    }

    static boolean ignoresLight() {
        return enabled() && WorldConfig.SPAWNERS_IGNORE_LIGHT.get();
    }

    static int pick(final net.minecraft.util.RandomSource random) {
        final int min = WorldConfig.SPAWNS_MIN.get();
        return min + random.nextInt(Math.max(0, WorldConfig.SPAWNS_MAX.get() - min) + 1);
    }
}
