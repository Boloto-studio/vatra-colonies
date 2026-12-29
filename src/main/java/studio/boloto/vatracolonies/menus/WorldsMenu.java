package studio.boloto.vatracolonies.menus;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Stream;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.FaviconTexture;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldSelectionList;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.storage.LevelSummary;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import studio.boloto.vatracolonies.menu.MenuScene;

/**
 * The player's worlds, with the camp beside them. Opening, renaming and deleting are the game's own, borrowed from its list, with all its
 * questions and safety copies.
 */
final class WorldsMenu extends MenuScreen {
    private static final Logger LOG = LogUtils.getLogger();
    private static final ResourceLocation NO_PICTURE = new ResourceLocation("textures/misc/unknown_server.png");
    private static final int X = 28, SIDE = X + 293, ROWS = 4, STEP = 46, TOP = 92;

    /** The game's screen, only there so that its list can go back to it: {@link ScreenSwap} then opens ours again. */
    static final class Usual extends SelectWorldScreen {
        @Nullable
        final Screen before;

        Usual(@Nullable Screen before) {
            super(before == null ? new TitleScreen() : before);
            this.before = before;
        }
    }

    private record World(LevelSummary about, String kind, String when, String played) {}

    /** Null until they were read. */
    @Nullable
    private List<World> worlds;
    private final Map<String, ResourceLocation> pictures = new HashMap<>();
    private final List<FaviconTexture> made = new ArrayList<>();
    private boolean looked, looking, gone;
    private int picked, first;
    private long clicked;

    WorldsMenu(@Nullable Screen before) {
        super(ScreenSwap.Kind.WORLDS, PauseMenu.text("worlds"), before);
    }

    // ---- reading them

    private void look() {
        looked = true;
        try {
            Path base = minecraft.getLevelSource().getBaseDir();
            Locale locale = Locale.forLanguageTag(minecraft.getLanguageManager().getSelected().replace('_', '-'));
            minecraft.getLevelSource().loadLevelSummaries(minecraft.getLevelSource().findLevelCandidates())
                    .thenApply(all -> all.stream().sorted().map(about -> new World(about, kind(about), when(about.getLastPlayed(), locale), played(base.resolve(about.getLevelId())))).toList())
                    .exceptionally(e -> {
                        LOG.warn("Could not read the worlds", e);
                        return null;
                    }).thenAcceptAsync(found -> {
                        if (gone) return;
                        if (found == null) {
                            ScreenSwap.giveUp(ScreenSwap.Kind.WORLDS, before, new IllegalStateException("The worlds could not be read"));
                            return;
                        }
                        worlds = found;
                        if (!looking) rebuildWidgets(); // otherwise the screen is being built right now anyway
                    }, minecraft);
        } catch (Exception e) {
            ScreenSwap.giveUp(ScreenSwap.Kind.WORLDS, before, e);
        }
    }

    private static String kind(LevelSummary about) {
        String kind = PauseMenu.text("worlds." + (about.isHardcore() ? "hardcore" : about.getGameMode().getName())).getString();
        return about.hasCheats() ? PauseMenu.text("worlds.cheats", kind).getString() : kind;
    }

    private static String when(long time, Locale locale) {
        if (time <= 0) return "";
        ZonedDateTime then = Instant.ofEpochMilli(time).atZone(ZoneId.systemDefault());
        LocalDate today = LocalDate.now();
        String clock = then.format(DateTimeFormatter.ofPattern("HH:mm", locale));
        if (then.toLocalDate().equals(today)) return PauseMenu.text("worlds.today", clock).getString();
        if (then.toLocalDate().equals(today.minusDays(1))) return PauseMenu.text("worlds.yesterday", clock).getString();
        return then.format(DateTimeFormatter.ofPattern(then.getYear() == today.getYear() ? "d MMMM" : "d MMMM yyyy", locale));
    }

    /** From the statistics the game keeps for each player; the longest, in case the world was also open to friends. */
    private static String played(Path world) {
        long ticks = 0;
        Path stats = world.resolve("stats");
        if (Files.isDirectory(stats)) try (Stream<Path> files = Files.list(stats)) {
            for (Path file : files.filter(f -> f.toString().endsWith(".json")).toList()) {
                try (Reader in = Files.newBufferedReader(file)) {
                    var time = JsonParser.parseReader(in).getAsJsonObject().getAsJsonObject("stats").getAsJsonObject("minecraft:custom").get("minecraft:play_time");
                    if (time != null) ticks = Math.max(ticks, time.getAsLong());
                } catch (Exception ignored) { // someone who never moved, or a damaged file
                }
            }
        } catch (Exception e) {
            LOG.debug("Could not read how long {} was played", world, e);
        }
        long minutes = ticks / 1200;
        if (minutes < 1) return "";
        return (minutes < 60 ? PauseMenu.text("worlds.minutes", minutes) : minutes < 120 ? PauseMenu.text("worlds.hour") : PauseMenu.text("worlds.hours", minutes / 60)).getString();
    }

    private ResourceLocation picture(String id) {
        return pictures.computeIfAbsent(id, key -> {
            Path icon = minecraft.getLevelSource().getBaseDir().resolve(id).resolve("icon.png");
            if (!Files.isRegularFile(icon)) return NO_PICTURE;
            FaviconTexture texture = null;
            try (InputStream in = Files.newInputStream(icon)) {
                texture = FaviconTexture.forWorld(minecraft.getTextureManager(), id);
                texture.upload(NativeImage.read(in));
                made.add(texture);
                return texture.textureLocation();
            } catch (Exception e) {
                LOG.warn("Could not read the picture of {}", id, e);
                if (texture != null) texture.close();
                return NO_PICTURE;
            }
        });
    }

    // ---- buttons

    @Nullable
    private World world() {
        return worlds == null || picked >= worlds.size() ? null : worlds.get(picked);
    }

    @Override
    protected void build() {
        if (!looked) {
            looking = true;
            look();
            looking = false;
        }
        World world = world();
        if (worlds != null) for (int k = first; k < Math.min(worlds.size(), first + ROWS); k++) {
            int at = k;
            World each = worlds.get(k);
            addRenderableWidget(new Book.Row(X + 20, TOP + (k - first) * STEP - 1, 250, 42, Component.literal(each.about.getLevelName()), k == picked, (g, w, h) -> row(g, each, w), () -> pick(at)));
        }
        TextButton play = new TextButton(X + 22, 280, 120, PauseMenu.text("worlds.play"), this::play).red(true);
        play.active = world != null && !world.about.isDisabled();
        if (world != null && world.about.isDisabled()) play.tip(PauseMenu.text(world.about.isLocked() ? "worlds.locked" : "worlds.newer"));
        addRenderableWidget(play);
        addRenderableWidget(new TextButton(X + 150, 280, 120, PauseMenu.text("worlds.new"), () -> minecraft.setScreen(new NewGameMenu(this))));
        addRenderableWidget(side(0, "worlds.change", world, WorldSelectionList.WorldListEntry::editWorld));
        addRenderableWidget(side(1, "worlds.again", world, WorldSelectionList.WorldListEntry::recreateWorld));
        addRenderableWidget(side(2, "worlds.delete", world, WorldSelectionList.WorldListEntry::deleteWorld));
        addRenderableWidget(new TextButton(SIDE, 280, 74, PauseMenu.text("worlds.back"), this::onClose));
    }

    private TextButton side(int k, String name, @Nullable World world, Consumer<WorldSelectionList.WorldListEntry> action) {
        TextButton button = new TextButton(SIDE, 60 + k * 28, 74, PauseMenu.text(name), () -> with(action));
        button.tip(PauseMenu.text(name + ".tip"));
        button.active = world != null && !world.about.isLocked();
        return button;
    }

    private void with(Consumer<WorldSelectionList.WorldListEntry> action) {
        World world = world();
        if (world == null) return;
        Usual usual = new Usual(before);
        usual.init(minecraft, width, height); // its list asks it which buttons to switch on
        WorldSelectionList list = new WorldSelectionList(usual, minecraft, width, height, 0, height, 36, "", null);
        action.accept(list.new WorldListEntry(list, world.about));
    }

    private void play() {
        with(WorldSelectionList.WorldListEntry::joinWorld);
    }

    private void pick(int k) {
        long now = Motion.now();
        boolean twice = k == picked && now - clicked < 350;
        clicked = now;
        picked = k;
        if (twice && !worlds.get(k).about.isDisabled()) play();
        else rebuildWidgets();
    }

    private boolean scroll(int by) {
        if (worlds == null) return false;
        int to = Math.max(0, Math.min(worlds.size() - ROWS, first + by));
        if (to != first) {
            first = to;
            rebuildWidgets();
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double amount) {
        return scroll(amount > 0 ? -1 : 1);
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (worlds != null && !worlds.isEmpty() && (key == GLFW.GLFW_KEY_DOWN || key == GLFW.GLFW_KEY_UP)) {
            picked = Math.max(0, Math.min(worlds.size() - 1, picked + (key == GLFW.GLFW_KEY_DOWN ? 1 : -1)));
            first = Math.max(Math.max(0, picked - ROWS + 1), Math.min(first, picked));
            rebuildWidgets();
            return true;
        }
        if (super.keyPressed(key, scan, modifiers)) return true;
        World world = world();
        if ((key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) && world != null && !world.about.isDisabled()) {
            play();
            return true;
        }
        return false;
    }

    // ---- drawing

    static void camp(Screen screen, GuiGraphics g) {
        if (!MenuScene.drawBehind(screen, g, 0)) screen.renderDirtBackground(g);
        Art.across(g, 0, 0, screen.width * .6f, screen.height, 0x9907090F, 0x0007090F);
    }

    @Override
    protected void behind(GuiGraphics g) {
        camp(this, g);
    }

    @Override
    protected void below(GuiGraphics g, int mouseX, int mouseY) {
        Art.panel(g, Book.LEATHER, X, 38, 380, 284);
        Art.panel(g, Art.PAPER, X + 10, 48, 274, 264);
        Book.title(g, getTitle().getString(), X + 22, 56, 260);
        Book.divider(g, X + 22, 76, 250);
        if (worlds == null) Book.line(g, PauseMenu.text("worlds.looking"), X + 22, TOP + 6, Book.SOFT);
        else if (worlds.isEmpty()) Book.line(g, PauseMenu.text("worlds.none"), X + 22, TOP + 6, Book.SOFT);
        else if (worlds.size() > ROWS) {
            int h = ROWS * STEP - 6, bar = Math.max(16, h * ROWS / worlds.size()), y = TOP + (h - bar) * first / (worlds.size() - ROWS);
            g.fill(X + 273, TOP, X + 276, TOP + h, 0xFFD3AA8A);
            g.fill(X + 273, y, X + 276, y + bar, 0xFF7D0D19);
        }
    }

    private void row(GuiGraphics g, World world, int w) {
        g.fill(3, 3, 65, 39, Art.DARK);
        Art.see();
        g.blit(picture(world.about.getLevelId()), 4, 4, 60, 34, 0, 14, 64, 36, 64, 64);
        Art.text(g, Art.shorten(world.about.getLevelName(), w - 76), 72, 6, Book.INK, 0);
        Art.text(g, Art.shorten(world.kind, w - 76), 72, 17, world.about.isHardcore() ? Book.RED : Book.SOFT, 0);
        Art.text(g, world.when, 72, 28, Book.SOFT, 0);
        Book.right(g, world.played, w - 6, 28, Book.SOFT);
    }

    @Override
    public void removed() {
        gone = true;
        made.forEach(FaviconTexture::close);
        made.clear();
        pictures.clear();
    }

    @Override
    public void added() {
        gone = false;
    }

    /** Back from another page: things may have changed. */
    void again() {
        looked = false;
        worlds = null;
    }
}
