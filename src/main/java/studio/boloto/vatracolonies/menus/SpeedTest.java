package studio.boloto.vatracolonies.menus;

import com.mojang.blaze3d.platform.GlUtil;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.GraphicsStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;
import studio.boloto.vatracolonies.VatraColonies;

/**
 * Measures how fast the game runs with different graphics settings, the same way on every computer. Does nothing unless the game folder has a
 * file {@code vatra-speed-test.txt} when a throwaway world (its name starts with dev-) is opened. Each line is one round: a name, a colon and settings, such as
 * {@code light: choice=potato shader=POTATO view=8}. Results go to {@code vatra-speed-test.tsv}. It changes the settings and doesn't put them back.
 */
@Mod.EventBusSubscriber(modid = VatraColonies.MOD_ID, value = Dist.CLIENT)
final class SpeedTest {
    private static final Logger LOG = LogUtils.getLogger();
    private static final String[] PARTS = {"turn", "fly", "crowd"};
    private static final double[] SECONDS = {8, 10, 6};
    private static final int HIGH = 40;

    private static List<Map<String, String>> rounds;
    private static Object looked;
    private static int round, part;
    private static long since, last;
    private static double settle, x, y, z;
    private static final List<Long> FRAMES = new ArrayList<>();
    private static double load;

    private SpeedTest() {}

    @SubscribeEvent
    static void frame(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null || minecraft.getSingleplayerServer() == null) return;
        try {
            if (looked != minecraft.getSingleplayerServer()) {
                looked = minecraft.getSingleplayerServer();
                begin(minecraft);
            }
            if (rounds != null) step(minecraft);
        } catch (Exception e) {
            LOG.error("The speed test failed", e);
            rounds = null;
        }
    }

    private static Path file(String end) {
        return Minecraft.getInstance().gameDirectory.toPath().resolve("vatra-speed-test." + end);
    }

    private static void begin(Minecraft minecraft) throws IOException {
        rounds = null;
        MinecraftServer server = minecraft.getSingleplayerServer();
        if (!Files.exists(file("txt")) || !server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).normalize().getFileName().toString().startsWith("dev-")) return;
        List<Map<String, String>> all = new ArrayList<>();
        for (String line : Files.readAllLines(file("txt"))) {
            if (line.isBlank() || line.startsWith("#")) continue;
            Map<String, String> settings = new LinkedHashMap<>();
            settings.put("name", line.substring(0, line.indexOf(':')).strip());
            for (String word : line.substring(line.indexOf(':') + 1).strip().split("\\s+")) if (!word.isEmpty()) settings.put(word.substring(0, word.indexOf('=')), word.substring(word.indexOf('=') + 1));
            all.add(settings);
        }
        LocalPlayer player = minecraft.player;
        x = Math.floor(player.getX());
        z = Math.floor(player.getZ());
        y = minecraft.level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, (int) x, (int) z) + 12;
        // creatures stand on a platform next to the start, all with their minds on
        List<String> commands = new ArrayList<>(List.of("gamerule doDaylightCycle false", "gamerule doWeatherCycle false", "gamerule doMobSpawning false", "gamerule sendCommandFeedback false", "time set 4000", "weather clear",
                "gamemode creative @a", "effect clear @a", "kill @e[tag=vatra_speed]"));
        int px = (int) x, py = (int) y + HIGH, pz = (int) z;
        commands.add("fill %d %d %d %d %d %d minecraft:grass_block".formatted(px - 12, py, pz + 10, px + 12, py, pz + 30));
        commands.add("fill %d %d %d %d %d %d minecraft:oak_fence hollow".formatted(px - 12, py + 1, pz + 10, px + 12, py + 1, pz + 30));
        commands.add("fill %d %d %d %d %d %d minecraft:air".formatted(px - 11, py + 1, pz + 11, px + 11, py + 1, pz + 29));
        String[] kinds = {"minecraft:cow", "minecraft:villager", "minecraft:husk", "minecraft:sheep", "minecraft:pillager"};
        for (int k = 0; k < 60; k++) commands.add("summon %s %d %d %d {Tags:[\"vatra_speed\"],PersistenceRequired:1b,Invulnerable:1b}".formatted(kinds[k % 5], px - 10 + k % 10 * 2, py + 1, pz + 12 + k / 10 * 3));
        server.execute(() -> {
            for (String command : commands) server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), command);
        });
        if (!Files.exists(file("tsv"))) Files.writeString(file("tsv"), "round\tpart\tfps\tslowest1%\tworst_ms\tover50ms\tcpu%\tmemory_mb\tfrom\tto\tcomputer\n");
        rounds = all;
        round = -1;
        next(minecraft);
    }

    private static void next(Minecraft minecraft) {
        if (++round >= rounds.size()) {
            rounds = null;
            LOG.info("Speed test done");
            minecraft.stop();
            return;
        }
        Map<String, String> settings = rounds.get(round);
        LOG.info("Speed test round {}", settings);
        apply(minecraft, settings);
        settle = Double.parseDouble(settings.getOrDefault("settle", "12"));
        part = -1;
        since = System.nanoTime();
    }

    private static void apply(Minecraft minecraft, Map<String, String> settings) {
        Options options = minecraft.options;
        settings.forEach((key, value) -> {
            switch (key) {
                case "choice" -> SettingsPages.take(value, options);
                case "view" -> options.renderDistance().set(Integer.parseInt(value));
                case "sim" -> options.simulationDistance().set(Integer.parseInt(value));
                case "entities" -> options.entityDistanceScaling().set(Double.parseDouble(value));
                case "blend" -> options.biomeBlendRadius().set(Integer.parseInt(value));
                case "plain" -> {
                    options.graphicsMode().set(value.equals("true") ? GraphicsStatus.FAST : GraphicsStatus.FANCY);
                    options.particles().set(value.equals("true") ? ParticleStatus.DECREASED : ParticleStatus.ALL);
                    options.entityShadows().set(!value.equals("true"));
                }
                case "horizon" -> OtherMods.horizon(Integer.parseInt(value));
                case "horizon_on" -> OtherMods.horizonShown(value.equals("true"));
                case "far" -> OtherMods.horizonTry(value);
                case "detail" -> OtherMods.horizonDetail(value);
                case "threads" -> OtherMods.horizonThreads(Integer.parseInt(value.split("/")[0]), Double.parseDouble(value.split("/")[1]));
                case "pack" -> OtherMods.shaderTry(value);
                case "shader" -> {
                    if (value.equals("off")) OtherMods.shaders(false);
                    else {
                        OtherMods.shaderProfile(value, OtherMods.shaders());
                        OtherMods.shaders(true);
                    }
                }
                default -> {
                    if (!key.equals("name") && !key.equals("settle")) throw new IllegalArgumentException("Unknown setting " + key);
                }
            }
        });
        options.enableVsync().set(false);
        options.framerateLimit().set(260);
        minecraft.levelRenderer.allChanged();
    }

    private static void step(Minecraft minecraft) throws IOException {
        minecraft.setScreen(null);
        long now = System.nanoTime();
        double age = (now - since) / 1e9, length = part < 0 ? settle : SECONDS[part];
        // a second of getting there before each part isn't counted
        double at = part < 0 ? 0 : age - 1;
        if (at >= 0 && part >= 0 && last != 0) FRAMES.add(now - last);
        last = at >= 0 ? now : 0;
        if (at >= length || part < 0 && age >= length) {
            if (part >= 0) write(minecraft, length);
            if (part == 0) net.minecraft.client.Screenshot.grab(minecraft.gameDirectory, "speed-" + rounds.get(round).get("name") + ".png", minecraft.getMainRenderTarget(), text -> {});
            FRAMES.clear();
            last = 0;
            since = now;
            if (++part == PARTS.length) next(minecraft);
            else ManagementFactory.getPlatformMXBean(com.sun.management.OperatingSystemMXBean.class).getProcessCpuLoad(); // counts from here
            return;
        }
        double t = Mth.clamp(at / length, 0, 1);
        switch (part) {
            case 1 -> look(minecraft.player, x + t * 160, y + 8, z, -90, 12);
            case 2 -> look(minecraft.player, x, y + HIGH + 5, z + 2, 0, 18);
            default -> look(minecraft.player, x, y, z, (float) (t * 360), 8);
        }
    }

    private static void look(LocalPlayer player, double x, double y, double z, float yaw, float pitch) {
        player.getAbilities().flying = true;
        player.setDeltaMovement(0, 0, 0);
        player.absMoveTo(x, y, z, yaw, pitch);
        player.yHeadRot = player.yHeadRotO = yaw;
    }

    private static void write(Minecraft minecraft, double length) throws IOException {
        long[] all = FRAMES.stream().mapToLong(Long::longValue).sorted().toArray();
        if (all.length == 0) return;
        double total = Arrays.stream(all).sum() / 1e9;
        load = ManagementFactory.getPlatformMXBean(com.sun.management.OperatingSystemMXBean.class).getProcessCpuLoad() * 100;
        long memory = (Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) >> 20, end = System.currentTimeMillis();
        String line = String.format(Locale.ROOT, "%s\t%s\t%.0f\t%.0f\t%.0f\t%d\t%.0f\t%d\t%.1f\t%.1f\t%s, %s, %d threads, %dx%d%n", rounds.get(round).get("name"), PARTS[part], all.length / total,
                1e9 / all[(int) (all.length * .99)], all[all.length - 1] / 1e6, Arrays.stream(all).filter(f -> f > 50_000_000).count(), load, memory, end / 1e3 - length, end / 1e3,
                GlUtil.getRenderer(), GlUtil.getCpuInfo(), Runtime.getRuntime().availableProcessors(), minecraft.getWindow().getWidth(), minecraft.getWindow().getHeight());
        Files.writeString(file("tsv"), line, StandardOpenOption.APPEND);
        LOG.info("Speed test: {}", line.strip());
    }
}
