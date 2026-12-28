package studio.boloto.vatracolonies.menus;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.LevelSummary;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import studio.boloto.vatracolonies.VatraColonies;

/**
 * Where the player was last, for the Continue board. Kept in vatra_last_world.txt in the game folder, one thing per line.
 *
 * @param where the world's folder, or the server's address
 * @param day   the day it was, or 0 if that isn't known
 */
@Mod.EventBusSubscriber(modid = VatraColonies.MOD_ID, value = Dist.CLIENT)
public record LastPlayed(boolean server, String where, String name, long day) {
    private static final Logger LOG = LogUtils.getLogger();
    private static final String FILE = "vatra_last_world.txt";
    @Nullable
    private static LastPlayed now;

    @SubscribeEvent
    public static void joined(ClientPlayerNetworkEvent.LoggingIn event) {
        Minecraft minecraft = Minecraft.getInstance();
        ServerData server = minecraft.getCurrentServer();
        if (minecraft.hasSingleplayerServer()) {
            Path folder = minecraft.getSingleplayerServer().getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
            now = new LastPlayed(false, folder.getFileName().toString(), minecraft.getSingleplayerServer().getWorldData().getLevelName(), 0);
        } else {
            now = server == null || server.isLan() ? null : new LastPlayed(true, server.ip, server.name, 0); // an open world on the network has another address next time
        }
        if (now != null) now.write();
    }

    @SubscribeEvent
    public static void left(ClientPlayerNetworkEvent.LoggingOut event) {
        if (now == null || event.getPlayer() == null) return; // also called when no world was open
        new LastPlayed(now.server, now.where, now.name, event.getPlayer().level().getDayTime() / 24000 + 1).write();
        now = null;
    }

    private static Path file() {
        return Minecraft.getInstance().gameDirectory.toPath().resolve(FILE);
    }

    private void write() {
        try {
            Files.write(file(), List.of(server ? "server" : "world", where, name.replaceAll("\\R", " "), Long.toString(day)));
        } catch (IOException | RuntimeException e) {
            LOG.warn("Could not remember the last world", e);
        }
    }

    /** What to continue with: the last place, or the world played most recently if that one is gone. Empty if there is nothing. */
    static CompletableFuture<LastPlayed> find() {
        Minecraft minecraft = Minecraft.getInstance();
        try {
            if (Files.exists(file())) {
                List<String> lines = Files.readAllLines(file());
                LastPlayed last = new LastPlayed(lines.get(0).equals("server"), lines.get(1), lines.get(2), Long.parseLong(lines.get(3)));
                if (last.server || minecraft.getLevelSource().levelExists(last.where)) return CompletableFuture.completedFuture(last);
            }
        } catch (IOException | RuntimeException e) {
            LOG.warn("Could not read which world was the last", e);
        }
        try {
            return minecraft.getLevelSource().loadLevelSummaries(minecraft.getLevelSource().findLevelCandidates()).thenApply(all -> all.stream()
                    .filter(world -> !world.isDisabled()).max(Comparator.comparingLong(LevelSummary::getLastPlayed))
                    .map(world -> new LastPlayed(false, world.getLevelId(), world.getLevelName(), 0)).orElse(null)).exceptionally(e -> {
                LOG.warn("Could not look for worlds", e);
                return null;
            });
        } catch (Exception e) {
            LOG.warn("Could not look for worlds", e);
            return CompletableFuture.completedFuture(null);
        }
    }

    void play(Screen before) {
        Minecraft minecraft = Minecraft.getInstance();
        if (server) join(before, where, name);
        else if (minecraft.getLevelSource().levelExists(where)) minecraft.createWorldOpenFlows().loadLevel(before, where);
        else minecraft.setScreen(new net.minecraft.client.gui.screens.worldselection.SelectWorldScreen(before));
    }

    static void join(Screen before, String address, String name) {
        ConnectScreen.startConnecting(before, Minecraft.getInstance(), ServerAddress.parseString(address), new ServerData(name, address, false), false);
    }
}
