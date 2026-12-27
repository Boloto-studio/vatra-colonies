package studio.boloto.vatracolonies.report;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.GlUtil;
import com.sun.management.OperatingSystemMXBean;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.lang.management.ManagementFactory;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.loading.FMLPaths;
import org.jetbrains.annotations.Nullable;

/** One report, as the text that is sent. Built from what the player typed, facts about the game and the cleaned files. */
final class Report {
    private static final int LOG_LINES = 2000, FILE_BYTES = 400_000, JAVA_CRASH_LINES = 158;

    private final JsonObject json = new JsonObject();
    private final JsonObject facts = new JsonObject();
    private final JsonArray files = new JsonArray();
    private final LogCleaner cleaner;

    /** On the game's own thread: it asks the graphics card for its name and looks at the world. */
    Report(String kind) {
        Minecraft mc = Minecraft.getInstance();
        cleaner = new LogCleaner(System.getProperty("user.name"), mc.getUser().getName(), mc.getUser().getUuid(), dashed(mc.getUser().getUuid()));
        json.addProperty("id", UUID.randomUUID().toString()); // so that sending twice doesn't make two reports
        json.addProperty("kind", kind);
        fact("Vatra", version());
        fact("System", System.getProperty("os.name") + " " + System.getProperty("os.version"));
        if (ManagementFactory.getOperatingSystemMXBean() instanceof OperatingSystemMXBean system) fact("Memory in the PC", gb(system.getTotalMemorySize()));
        fact("Graphics", GlUtil.getRenderer());
        if (kind.equals("crash")) return; // what follows is about now, not about the crash
        Runtime java = Runtime.getRuntime();
        fact("Game memory", gb(java.totalMemory() - java.freeMemory()) + " of " + gb(java.maxMemory()));
        if (mc.level == null || mc.player == null) {
            fact("Where", "main menu");
            return;
        }
        fact("World", (mc.hasSingleplayerServer() ? "own world" : "server") + ", day " + (mc.level.getDayTime() / 24000 + 1));
        fact("Where", mc.level.dimension().location() + ", " + mc.level.getBiome(mc.player.blockPosition()).unwrapKey().map(key -> key.location().toString()).orElse("?"));
        fact("Frames per second", String.valueOf(mc.getFps()));
    }

    void say(String text, String before, String severity, String contact) {
        json.addProperty("text", text.trim());
        json.addProperty("before", before.trim());
        json.addProperty("severity", severity);
        json.addProperty("contact", contact.trim());
    }

    private void fact(String name, String value) {
        facts.addProperty(name, value);
    }

    void addPicture(byte[] png) throws IOException {
        BufferedImage full = ImageIO.read(new ByteArrayInputStream(png));
        int width = Math.min(1280, full.getWidth()), height = full.getHeight() * width / full.getWidth();
        BufferedImage small = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        var g = small.createGraphics();
        g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(full, 0, 0, width, height, null);
        g.dispose();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(small, "jpg", out);
        add("picture.jpg", out.toByteArray());
    }

    void addLog(String name, Path file) throws IOException {
        if (!Files.isRegularFile(file)) return;
        List<String> lines = tail(file).lines().toList();
        add(name, cleaner.text(lines.subList(Math.max(0, lines.size() - LOG_LINES), lines.size())).getBytes(StandardCharsets.UTF_8));
    }

    void addCrash(Path file) throws IOException {
        List<String> lines = head(file).lines().toList();
        // Java's own crash files go on with everything the computer has loaded, which is private and of no use here
        if (CrashWatch.isJavaCrash(file)) lines = lines.subList(0, Math.min(JAVA_CRASH_LINES, lines.size()));
        add("crash.txt", cleaner.text(lines).getBytes(StandardCharsets.UTF_8));
    }

    /** The mod files, so that added or missing ones can be found. */
    void addMods() {
        StringBuilder mods = new StringBuilder();
        try (Stream<Path> list = Files.list(FMLPaths.MODSDIR.get())) {
            list.map(path -> path.getFileName().toString()).filter(name -> name.endsWith(".jar")).sorted().forEach(name -> mods.append(name).append('\n'));
        } catch (IOException e) {
            ModList.get().getMods().forEach(mod -> mods.append(mod.getModId()).append(' ').append(mod.getVersion()).append('\n'));
        }
        add("mods.txt", mods.toString().getBytes(StandardCharsets.UTF_8));
    }

    private void add(String name, byte[] data) {
        JsonObject file = new JsonObject();
        file.addProperty("name", name);
        file.addProperty("data", Base64.getEncoder().encodeToString(data));
        files.add(file);
    }

    String text() {
        json.add("facts", facts);
        json.add("files", files);
        return new Gson().toJson(json);
    }

    private static String head(Path file) throws IOException {
        try (var in = Files.newInputStream(file)) {
            return new String(in.readNBytes(FILE_BYTES), StandardCharsets.UTF_8);
        }
    }

    private static String tail(Path file) throws IOException {
        try (RandomAccessFile in = new RandomAccessFile(file.toFile(), "r")) {
            in.seek(Math.max(0, in.length() - FILE_BYTES));
            if (in.getFilePointer() > 0) in.readLine(); // half a line could slip past the cleaner
            byte[] bytes = new byte[(int) Math.min(FILE_BYTES, in.length() - in.getFilePointer())];
            in.readFully(bytes);
            return new String(bytes, StandardCharsets.UTF_8);
        }
    }

    /** The launcher keeps the pack as a Git copy, so its current commit says exactly which version this is. */
    private static String version() {
        Path game = FMLPaths.GAMEDIR.get();
        String name = read(game.resolve("config/vatra-version.txt"));
        String head = read(game.resolve(".git/HEAD"));
        String commit = head;
        if (head != null && head.startsWith("ref: ")) {
            String ref = head.substring(5);
            commit = read(game.resolve(".git").resolve(ref));
            String packed = commit == null ? read(game.resolve(".git/packed-refs")) : null;
            if (packed != null) commit = packed.lines().filter(line -> line.endsWith(" " + ref)).map(line -> line.split(" ")[0]).findFirst().orElse(null);
        }
        return (name == null ? "unknown" : name.lines().findFirst().orElse("unknown")) + (commit != null && commit.matches("[0-9a-f]{40}") ? " " + commit : "");
    }

    @Nullable
    private static String read(Path file) {
        try {
            return Files.readString(file).trim();
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    private static String dashed(String id) {
        return id == null ? null : id.replaceFirst("^(\\w{8})(\\w{4})(\\w{4})(\\w{4})(\\w{12})$", "$1-$2-$3-$4-$5");
    }

    private static String gb(long bytes) {
        return String.format(java.util.Locale.ROOT, "%.1f GB", bytes / 1073741824.0);
    }
}
