package studio.boloto.vatracolonies.world;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.registries.ForgeRegistries;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** Villager Recruits' soldiers, by reflection so the mod isn't needed. */
public final class Guards {
    private static final Map<Class<?>, Optional<Method>> IS_OWNED = new ConcurrentHashMap<>();

    private Guards() {}

    /** A soldier nobody has hired. Others who aren't soldiers: false. */
    public static boolean isFree(final Entity entity) {
        return owned(entity) == 0;
    }

    public static boolean isNoble(final Entity entity) {
        return "villager_noble".equals(ForgeRegistries.ENTITY_TYPES.getKey(entity.getType()).getPath());
    }

    public static boolean isHired(final Entity entity) {
        return owned(entity) == 1;
    }

    /** A player near this guard whom a villager near them hates as much as iron golems need to attack. */
    public static Player hatedPlayer(final Mob guard) {
        final AABB around = guard.getBoundingBox().inflate(30, 10, 30);
        for (final Player player : guard.level().players()) {
            if (player.isCreative() || player.isSpectator() || !player.getBoundingBox().intersects(around) || !guard.canAttack(player)) continue;
            for (final Villager villager : guard.level().getEntitiesOfClass(Villager.class, around)) {
                if (villager.getPlayerReputation(player) <= -100) return player;
            }
        }
        return null;
    }

    private static int owned(final Entity entity) {
        final Optional<Method> method = IS_OWNED.computeIfAbsent(entity.getClass(), type -> {
            if (!"recruits".equals(ForgeRegistries.ENTITY_TYPES.getKey(entity.getType()).getNamespace())) return Optional.empty();
            try {
                return Optional.of(type.getMethod("isOwned"));
            } catch (final NoSuchMethodException e) {
                return Optional.empty();
            }
        });
        if (method.isEmpty()) return -1;
        try {
            return (boolean) method.get().invoke(entity) ? 1 : 0;
        } catch (final ReflectiveOperationException e) {
            return -1;
        }
    }
}
