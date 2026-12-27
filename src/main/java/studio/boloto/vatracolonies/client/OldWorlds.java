package studio.boloto.vatracolonies.client;

import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientChunkCache;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.entity.EntityLookup;
import net.minecraft.world.level.entity.EntitySectionStorage;
import net.minecraft.world.level.entity.EntityTickList;
import net.minecraft.world.level.entity.TransientEntitySectionManager;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import org.slf4j.Logger;
import studio.boloto.vatracolonies.VatraColonies;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReferenceArray;
import java.util.function.Consumer;

/**
 * The game makes a new client world for every change of dimension. Some mods kept hold of the old ones, about 25 MB each, until the
 * game ran out of memory. This drops what Distant Horizons and Cold Sweat still remember of worlds the player has left;
 * EntitySectionStorageMixin does the same for Valkyrien Skies. Reflection, so that neither mod is needed.
 */
@Mod.EventBusSubscriber(modid = VatraColonies.MOD_ID, value = Dist.CLIENT)
public final class OldWorlds {
    private static final Logger LOG = LogUtils.getLogger();
    private static final int INTERVAL = 200; // ticks: old chunks can still arrive for a moment after the change
    private static final List<String> COLD_SWEAT = List.of("EntityTempManager", "ShearableFurManager", "ItemInsulationManager");

    private static final List<WeakReference<ClientLevel>> LEFT = new ArrayList<>();
    private static WeakReference<ClientLevel> last = new WeakReference<>(null);
    private static int ticks;
    private static boolean distantHorizons = true;
    private static boolean coldSweat = true;
    private static boolean fabric = true;

    private OldWorlds() {
    }

    @SubscribeEvent
    public static void onTick(final TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        final ClientLevel level = Minecraft.getInstance().level;
        if (coldSweat && level != last.get()) {
            clearColdSweat();
        }
        if (level != last.get()) {
            if (last.get() != null) LEFT.add(last);
            last = new WeakReference<>(level);
            ticks = 0;
        }
        if (++ticks % INTERVAL != 0) return;
        if (distantHorizons) clearDistantHorizons(level);
        LEFT.forEach(old -> dropChunks(old.get()));
        LEFT.clear();
    }

    /**
     * Distant Horizons' unfinished jobs, and a few mods that remember one entity or player, can keep an old world for a long time.
     * Without its chunks that costs next to nothing. Anything that still asks it for a chunk gets the game's empty one.
     */
    private static void dropChunks(final ClientLevel level) {
        if (level == null || level == Minecraft.getInstance().level) return;
        final AtomicReferenceArray<LevelChunk> chunks = chunksOf(ObfuscationReflectionHelper.getPrivateValue(ClientChunkCache.class, level.getChunkSource(), "f_104410_"));
        for (int i = 0; i < chunks.length(); i++) chunks.set(i, null);
        clearFabric(level);
        try {
            dropContents(level);
        } catch (final RuntimeException e) {
            LOG.warn("Couldn't empty an old world completely, memory use may grow", e);
        }
    }

    /**
     * Citadel, Iron's Spellbooks, Immersive Melodies and others remember the last creature they drew or heard, and that creature
     * remembers its world. Working blocks lead back to their chunks and creatures to each other, so a city stayed in memory in full.
     */
    private static void dropContents(final ClientLevel level) {
        ((List<?>) get(Level.class, level, "f_151512_")).clear(); // working blocks
        ((List<?>) get(Level.class, level, "f_151503_")).clear();
        final Object entities = get(ClientLevel.class, level, "f_171631_");
        final Object lookup = get(TransientEntitySectionManager.class, entities, "f_157637_");
        ((Map<?, ?>) get(EntityLookup.class, lookup, "f_156807_")).clear();
        ((Map<?, ?>) get(EntityLookup.class, lookup, "f_156808_")).clear();
        final Object sections = get(TransientEntitySectionManager.class, entities, "f_157638_");
        ((Map<?, ?>) get(EntitySectionStorage.class, sections, "f_156852_")).clear();
        ((Set<?>) get(EntitySectionStorage.class, sections, "f_156853_")).clear();
        final Object ticking = get(ClientLevel.class, level, "f_171630_");
        for (final String name : List.of("f_156903_", "f_156904_")) ((Map<?, ?>) get(EntityTickList.class, ticking, name)).clear();
        level.players().clear();
        level.clearTintCaches();
        // the game itself allows for a world without light data
        final LevelLightEngine light = level.getChunkSource().getLightEngine();
        ObfuscationReflectionHelper.setPrivateValue(LevelLightEngine.class, light, null, "f_75802_");
        ObfuscationReflectionHelper.setPrivateValue(LevelLightEngine.class, light, null, "f_75803_");
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Object get(final Class owner, final Object from, final String name) {
        return ObfuscationReflectionHelper.getPrivateValue(owner, from, name);
    }

    /** Fabric's own list of a world's chunks (it comes along inside other mods) is never emptied for a world that is left. */
    private static void clearFabric(final ClientLevel level) {
        if (!fabric) return;
        try {
            ((Set<?>) level.getClass().getMethod("fabric_getLoadedChunks").invoke(level)).clear();
        } catch (final NoSuchMethodException e) {
            fabric = false; // not installed
        } catch (final ReflectiveOperationException | RuntimeException e) {
            fabric = false;
            LOG.warn("Couldn't clear Fabric's list of chunks from old worlds, memory use may grow", e);
        }
    }

    /** ClientChunkCache.Storage.chunks: the class can't be named from here. */
    @SuppressWarnings("unchecked")
    private static <T> AtomicReferenceArray<LevelChunk> chunksOf(final T storage) {
        return ObfuscationReflectionHelper.getPrivateValue((Class<? super T>) storage.getClass(), storage, "f_104466_");
    }

    /** Animals whose temperature or fur was looked up. The list fills again by itself. */
    private static void clearColdSweat() {
        try {
            for (final String name : COLD_SWEAT) {
                final Object cache = Class.forName("com.momosoftworks.coldsweat.common.capability.handler." + name).getField("CAP_CACHE").get(null);
                cache.getClass().getMethod("clearClient").invoke(cache);
            }
        } catch (final ClassNotFoundException e) {
            coldSweat = false; // not installed
        } catch (final ReflectiveOperationException | RuntimeException e) {
            coldSweat = false;
            LOG.warn("Couldn't clear Cold Sweat's list of animals from old worlds, memory use may grow", e);
        }
    }

    /** Chunks waiting for their world's distant terrain to load. Those of a world that is gone would wait forever. */
    private static void clearDistantHorizons(final ClientLevel level) {
        try {
            final Class<?> api = Class.forName("com.seibel.distanthorizons.core.api.internal.ClientApi");
            final Map<?, ?> waiting = (Map<?, ?>) api.getField("waitingChunkByClientLevelAndPos").get(api.getField("INSTANCE").get(null));
            for (final Object key : waiting.keySet()) { // a ConcurrentHashMap, so removing while looping is fine
                final Object wrapper = key.getClass().getField("first").get(key);
                if (wrapper.getClass().getMethod("getWrappedMcObject").invoke(wrapper) != level) waiting.remove(key);
            }
        } catch (final ClassNotFoundException e) {
            distantHorizons = false; // not installed
        } catch (final ReflectiveOperationException | RuntimeException e) {
            distantHorizons = false;
            LOG.warn("Couldn't clear Distant Horizons' chunks from old worlds, memory use may grow", e);
        }
    }

    /** A listener that doesn't keep its owner in memory. */
    public static Consumer<Object> weak(final Consumer<Object> listener) {
        final WeakReference<Consumer<Object>> reference = new WeakReference<>(listener);
        return event -> {
            final Consumer<Object> target = reference.get();
            if (target != null) target.accept(event);
        };
    }
}
