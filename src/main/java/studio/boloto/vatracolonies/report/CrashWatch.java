package studio.boloto.vatracolonies.report;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.Optional;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;
import studio.boloto.vatracolonies.VatraColonies;

/** At the first main menu: is there a crash file from after the last start? Then ask whether to send it. */
@Mod.EventBusSubscriber(modid = VatraColonies.MOD_ID, value = Dist.CLIENT)
public final class CrashWatch {
    /** Its date is the last start that looked for crashes. */
    private static final Path LOOKED = ReportSender.FOLDER.resolve("last-look"), NEVER = ReportSender.FOLDER.resolve("never-ask");
    private static boolean done;
    private static int ticks;

    private CrashWatch() {}

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        if (done || event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (!(mc.screen instanceof TitleScreen) || mc.getOverlay() != null || ++ticks < 20) return;
        done = true;
        try {
            Optional<Path> crash = newest();
            Files.createDirectories(ReportSender.FOLDER);
            Files.writeString(LOOKED, "");
            if (crash.isPresent() && !Files.exists(NEVER)) mc.setScreen(new CrashScreen(crash.get()));
        } catch (IOException e) {
            LogUtils.getLogger().warn("Couldn't look for crash reports", e);
        }
        ReportSender.run(ReportSender::sendWaiting);
    }

    private static Optional<Path> newest() throws IOException {
        if (!Files.exists(LOOKED)) return Optional.empty(); // the first start ever
        long since = Files.getLastModifiedTime(LOOKED).toMillis();
        Path game = FMLPaths.GAMEDIR.get(), reports = game.resolve("crash-reports");
        try (Stream<Path> own = Files.isDirectory(reports) ? Files.list(reports) : Stream.empty(); Stream<Path> java = Files.list(game)) {
            return Stream.concat(own.filter(file -> file.getFileName().toString().matches("crash-.*\\.txt")), java.filter(CrashWatch::isJavaCrash))
                    .filter(file -> changed(file) > since).max(Comparator.comparingLong(CrashWatch::changed));
        }
    }

    static boolean isJavaCrash(Path file) {
        return file.getFileName().toString().matches("hs_err_pid\\d+\\.log");
    }

    private static long changed(Path file) {
        try {
            return Files.getLastModifiedTime(file).toMillis();
        } catch (IOException e) {
            return 0;
        }
    }

    static void neverAsk() {
        try {
            Files.writeString(NEVER, "Delete this file to be asked about crashes again.\n");
        } catch (IOException e) {
            LogUtils.getLogger().warn("Couldn't save the choice", e);
        }
    }
}
