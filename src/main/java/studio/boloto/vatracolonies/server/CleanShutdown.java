package studio.boloto.vatracolonies.server;

import com.mojang.logging.LogUtils;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;
import studio.boloto.vatracolonies.VatraColonies;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;

/**
 * Custom NPCs and Recruits never close their background threads, so a server that has had a player on it stays running
 * after "stop" and has to be killed. This closes them once the world is saved. Distant Horizons can leave threads that
 * wait for land the stopped server will never load. Those can't be woken, so the whole program is ended after a while.
 * Dedicated servers only: in single-player the same threads are needed again for the next world.
 */
@Mod.EventBusSubscriber(modid = VatraColonies.MOD_ID)
public final class CleanShutdown {
    private static final Logger LOG = LogUtils.getLogger();
    private static final Map<String, String> THREADS = Map.of(
            "noppes.npcs.util.CustomNPCsScheduler", "executor",
            "com.talhanation.recruits.entities.ai.async.AsyncManager", "executor",
            "com.talhanation.recruits.util.DelayedExecutor", "scheduler");

    private CleanShutdown() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onStopped(ServerStoppedEvent event) {
        if (!event.getServer().isDedicatedServer()) return;
        THREADS.forEach((type, name) -> {
            try {
                Field field = Class.forName(type).getDeclaredField(name);
                field.setAccessible(true);
                if (field.get(null) instanceof ExecutorService threads) threads.shutdownNow();
            } catch (ClassNotFoundException e) {
                // that mod isn't installed
            } catch (ReflectiveOperationException | RuntimeException e) {
                LOG.warn("Couldn't close the threads of {}, the server may not exit by itself", type, e);
            }
        });
        Thread end = new Thread(CleanShutdown::endProgram, "Vatra shutdown");
        end.setDaemon(true); // if nothing else is running, the program ends without waiting for this
        end.start();
    }

    private static void endProgram() {
        try {
            Thread.sleep(10_000);
        } catch (InterruptedException e) {
            return;
        }
        List<String> left = Thread.getAllStackTraces().keySet().stream()
                .filter(thread -> !thread.isDaemon() && !thread.getName().equals("DestroyJavaVM")).map(Thread::getName).sorted().toList();
        LOG.info("The world is saved. Ending the server, because these threads are still running: {}", left);
        System.exit(0);
    }
}
