package studio.boloto.vatracolonies;

import com.mojang.logging.LogUtils;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

/**
 * Cold Sweat remembers every creature whose temperature or fur it looked up, and only forgets the ones that die. Creatures whose area
 * is unloaded stayed in memory for good, with everything they hold on to. This forgets them too. Reflection, so Cold Sweat isn't needed.
 */
@Mod.EventBusSubscriber(modid = VatraColonies.MOD_ID)
public final class LeftAnimals {
    private static List<Object> caches;
    private static Method remove;

    private LeftAnimals() {
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLeave(final EntityLeaveLevelEvent event) {
        if (caches == null) find();
        try {
            for (final Object cache : caches) remove.invoke(cache, event.getEntity()); // it picks the client's or the server's list itself
        } catch (final ReflectiveOperationException | RuntimeException e) {
            caches = List.of();
            LogUtils.getLogger().warn("Couldn't clear a creature from Cold Sweat's lists, memory use may grow", e);
        }
    }

    private static synchronized void find() {
        if (caches != null) return;
        final List<Object> found = new ArrayList<>();
        try {
            for (final String name : List.of("EntityTempManager", "ShearableFurManager")) {
                final Object cache = Class.forName("com.momosoftworks.coldsweat.common.capability.handler." + name).getField("CAP_CACHE").get(null);
                remove = cache.getClass().getMethod("remove", ICapabilityProvider.class);
                found.add(cache);
            }
        } catch (final ClassNotFoundException e) {
            found.clear(); // not installed
        } catch (final ReflectiveOperationException | RuntimeException e) {
            found.clear();
            LogUtils.getLogger().warn("Couldn't find Cold Sweat's lists of creatures, memory use may grow", e);
        }
        caches = found;
    }
}
