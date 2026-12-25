package studio.boloto.vatracolonies;

import com.mojang.logging.LogUtils;
import com.sun.jna.Function;
import com.sun.jna.Platform;
import org.slf4j.Logger;

/**
 * On Linux, memory the game frees outside the Java heap often stays with the process: glibc keeps it for later and can pile up
 * gigabytes while chunks load and unload. Asking for it back every so often keeps the total flat. A request takes about 15 ms and
 * runs on its own thread. Does nothing on Windows, on macOS, or where the C library has no malloc_trim (Alpine).
 */
final class LinuxMemory {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final long INTERVAL_MS = 30_000;

    private LinuxMemory() {
    }

    static void start() {
        if (!Platform.isLinux()) {
            return;
        }
        final Function trim;
        try {
            trim = Function.getFunction("c", "malloc_trim");
        } catch (final UnsatisfiedLinkError e) {
            LOGGER.info("This system's C library has no malloc_trim, so freed memory isn't handed back early");
            return;
        }
        final Thread thread = new Thread(() -> run(trim), "Vatra memory return");
        thread.setDaemon(true);
        thread.setPriority(Thread.MIN_PRIORITY);
        thread.start();
        LOGGER.info("Handing freed memory back to Linux every {} seconds", INTERVAL_MS / 1000);
    }

    private static void run(final Function trim) {
        try {
            while (true) {
                Thread.sleep(INTERVAL_MS);
                trim.invokeInt(new Object[] {0L});
            }
        } catch (final InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
