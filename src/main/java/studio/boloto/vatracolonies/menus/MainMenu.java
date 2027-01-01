package studio.boloto.vatracolonies.menus;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.FaviconTexture;
import net.minecraft.client.gui.screens.LanguageSelectScreen;
import net.minecraft.client.gui.screens.OptionsScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.multiplayer.SafetyScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.client.renderer.PanoramaRenderer;
import net.minecraft.client.resources.language.LanguageInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import studio.boloto.vatracolonies.menu.SkinScreen;
import studio.boloto.vatracolonies.report.ReportScreen;

/**
 * The main menu: boards on two ropes in front of the camp. It is still a {@link TitleScreen}, because the camp, the crash question and other mods
 * look for one, but draws nothing of it.
 */
final class MainMenu extends TitleScreen {
    private static final Logger LOG = LogUtils.getLogger();
    private static final String WEBSITE = "https://vatra.boloto.studio";
    private static final ResourceLocation NO_PICTURE = new ResourceLocation("textures/misc/unknown_server.png");
    private static final int X = 30, WIDTH = 156, LEFT_ROPE = X + 16, RIGHT_ROPE = X + 137;

    /** Things that hang on the ropes at one height and come down together. */
    private record Hung(int y, int from, List<Wood> boards) {}

    private final PanoramaRenderer background = new PanoramaRenderer(TitleScreen.CUBE_MAP);
    private final List<Hung> hung = new ArrayList<>();
    private final String version = version();
    private long born = Motion.now();
    private Fit fit = new Fit(1, 0, 0, Fit.W, Fit.H);
    @Nullable
    private LastPlayed last;
    private boolean looked, building, failed;
    @Nullable
    private FaviconTexture picture;

    // ---- buttons

    @Override
    protected void init() {
        try {
            fit = Fit.of(width, height, false);
            minecraft.setConnectedToRealms(false);
            minecraft.getTextureManager().getTexture(Art.LOGO).setFilter(true, false); // it is shown smaller than it is
            if (!looked) {
                looked = building = true;
                LastPlayed.find().thenAcceptAsync(found -> {
                    last = found;
                    // an answer that was there at once comes back during init, which builds the boards itself right after
                    if (found != null && minecraft.screen == this && !building) rebuildWidgets();
                }, minecraft);
                building = false;
            }
            build();
        } catch (Exception | LinkageError | AssertionError e) {
            fail(e);
        }
    }

    private void build() {
        FirstGraphics.pick();
        hung.clear();
        if (last != null) {
            Component where = last.day() > 0 ? PauseMenu.text("continue.day", last.name(), last.day()) : Component.literal(last.name());
            LastPlayed place = last;
            hang(96, 0, new SignButton(X - 4, 96, PauseMenu.text("continue"), where, picture(), () -> place.play(this))
                    .tip(PauseMenu.text(last.server() ? "continue.server" : "continue.tip")));
        }
        hang(144, last == null ? 0 : 130, new TextButton(X, 144, WIDTH, PauseMenu.text("singleplayer"), this::worlds));
        String address = server();
        TextButton multiplayer = new TextButton(X, 173, WIDTH, PauseMenu.text("multiplayer"), () -> {
            if (address != null && !hasShiftDown()) LastPlayed.join(this, address, "Vatra");
            else minecraft.setScreen(minecraft.options.skipMultiplayerWarning ? new JoinMultiplayerScreen(this) : new SafetyScreen(this));
        });
        multiplayer.active = minecraft.allowsMultiplayer();
        if (!multiplayer.active) multiplayer.tip(Component.translatable("title.multiplayer.disabled"));
        else if (address != null) multiplayer.tip(PauseMenu.text("multiplayer.tip"));
        hang(173, 162, multiplayer);
        hang(202, 191, new TextButton(X, 202, WIDTH, PauseMenu.text("settings"), () -> minecraft.setScreen(new OptionsScreen(this, minecraft.options))));

        LanguageInfo language = minecraft.getLanguageManager().getLanguage(minecraft.getLanguageManager().getSelected());
        Component speaks = PauseMenu.text("language", language == null ? "?" : language.name());
        hang(236, 220, tile(0, "web", PauseMenu.text("website"), () -> ConfirmLinkScreen.confirmLinkNow(WEBSITE, this, true)),
                tile(1, "skin", PauseMenu.text("change_skin"), () -> minecraft.setScreen(new SkinScreen())),
                tile(2, "lang", speaks, () -> minecraft.setScreen(MenusConfig.settings.get() && !ScreenSwap.isBroken(ScreenSwap.Kind.SETTINGS) ? new SettingsMenu(this).at(SettingsMenu.Tab.LANG)
                        : new LanguageSelectScreen(this, minecraft.options, minecraft.getLanguageManager()))),
                tile(3, "bug", PauseMenu.text("report"), () -> minecraft.setScreen(new ReportScreen())));
        hang(278, 260, new TextButton(X, 278, WIDTH, PauseMenu.text("quit"), minecraft::stop).red(true));
        move();
    }

    private void hang(int y, int from, Wood... boards) {
        for (Wood board : boards) addRenderableWidget(board);
        hung.add(new Hung(y, from, List.of(boards)));
    }

    private static TileButton tile(int k, String icon, Component name, Runnable action) {
        return new TileButton(X + Math.round(k * 130 / 3f), 236, icon, name, action);
    }

    /** The pack's own page between the menu and the list of worlds, as long as FancyMenu has it; otherwise the list. */
    private void worlds() {
        if (MenusConfig.worlds.get() && !ScreenSwap.isBroken(ScreenSwap.Kind.WORLDS)) {
            minecraft.setScreen(new WorldsMenu(this));
            return;
        }
        Screen next = OtherMods.has("fancymenu") ? OtherMods.page("singleplayer", this) : null;
        minecraft.setScreen(next != null ? next : new SelectWorldScreen(this));
    }

    /** The server's address, from the file FancyMenu's button also read. */
    @Nullable
    private String server() {
        Path file = minecraft.gameDirectory.toPath().resolve("config/fancymenu/assets/server.txt");
        try {
            return Files.exists(file) ? Files.readAllLines(file).stream().map(String::trim).filter(line -> !line.isEmpty()).findFirst().orElse(null) : null;
        } catch (IOException | RuntimeException e) {
            LOG.warn("Could not read the server's address", e);
            return null;
        }
    }

    private String version() {
        Path file = net.minecraft.client.Minecraft.getInstance().gameDirectory.toPath().resolve("config/vatra-version.txt");
        try {
            return Files.exists(file) ? "Vatra " + Files.readString(file).trim() : "Vatra";
        } catch (IOException | RuntimeException e) {
            return "Vatra";
        }
    }

    /** The world's or server's own picture, if it has one. */
    private ResourceLocation picture() {
        if (picture != null) return picture.textureLocation();
        FaviconTexture made = null;
        try {
            NativeImage image = null;
            if (last.server()) {
                ServerList servers = new ServerList(minecraft);
                servers.load();
                ServerData known = servers.get(last.where());
                if (known != null && known.getIconBytes() != null) image = NativeImage.read(known.getIconBytes());
            } else {
                Path icon = minecraft.getLevelSource().getBaseDir().resolve(last.where()).resolve("icon.png");
                if (Files.isRegularFile(icon)) try (InputStream in = Files.newInputStream(icon)) {
                    image = NativeImage.read(in);
                }
            }
            if (image == null) return NO_PICTURE;
            made = last.server() ? FaviconTexture.forServer(minecraft.getTextureManager(), last.where()) : FaviconTexture.forWorld(minecraft.getTextureManager(), last.where());
            made.upload(image);
            picture = made;
            return made.textureLocation();
        } catch (Exception e) {
            LOG.warn("Could not read the picture of the last world", e);
            if (made != null) made.close();
            return NO_PICTURE;
        }
    }

    // ---- drawing

    /** The boards drop in one after another and swing a little. */
    private float drop(int turn) {
        return -230 * (1 - Motion.settle(Motion.part(born, turn * 70, 620)));
    }

    private float swing(int turn) {
        float t = Motion.part(born, turn * 70 + 300, 700);
        return t <= 0 || t >= 1 ? 0 : (float) (2 * (1 - t) * Math.sin(t * Math.PI * 3));
    }

    private void move() {
        for (int k = 0; k < hung.size(); k++) {
            for (Wood board : hung.get(k).boards) {
                board.shiftX = swing(k);
                board.shiftY = drop(k);
            }
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        if (failed) return;
        PoseStack.Pose start = g.pose().last();
        try {
            if (minecraft.getOverlay() != null) born = Motion.now(); // the loading screen is still in front
            background.render(partialTick, 1); // draws the camp instead, when that is on
            Art.across(g, 0, 0, width * .19f, height, 0xFF07090F, 0xFF07090F);
            Art.across(g, width * .19f, 0, width * .32f, height, 0xFF07090F, 0xD807090F);
            Art.across(g, width * .32f, 0, width * .58f, height, 0xD807090F, 0x0007090F);

            fit.push(g);
            int x = (int) Math.floor(fit.toX(mouseX)), y = (int) Math.floor(fit.toY(mouseY));
            move();
            for (int k = 0; k < hung.size(); k++) {
                Hung each = hung.get(k);
                int top = each.from == 0 ? fit.top() - 4 : each.from;
                g.pose().pushPose();
                g.pose().translate(Art.snap(swing(k)), Art.snap(drop(k)), 0);
                Art.rope(g, LEFT_ROPE, each.from == 0 ? top - 230 : top, each.y + 2);
                Art.rope(g, RIGHT_ROPE, each.from == 0 ? top - 230 : top, each.y + 2);
                g.pose().popPose();
            }
            g.flush();
            RenderSystem.enableBlend();
            RenderSystem.setShaderColor(1, 1, 1, Motion.part(born, 0, 800));
            g.blit(Art.LOGO, 18, 14, 216, 44, 0, 0, 1000, 204, 1000, 204);
            RenderSystem.setShaderColor(1, 1, 1, 1);
            for (GuiEventListener child : children()) if (child instanceof Wood board) board.render(g, x, y, partialTick);

            Art.text(g, version, fit.right() - 8 - font.width(version), fit.bottom() - 14, 0xB3E1B79D, 0);
            for (GuiEventListener child : children()) {
                if (child instanceof Wood board && board.isHovered() && board.tip != null) MenuScreen.tip(g, fit, board.tip, x, y);
            }
            g.pose().popPose();
        } catch (Exception | LinkageError | AssertionError e) {
            while (g.pose().last() != start && !g.pose().clear()) g.pose().popPose();
            RenderSystem.setShaderColor(1, 1, 1, 1);
            fail(e);
        }
    }

    Fit fit() {
        return fit;
    }

    private void fail(Throwable e) {
        failed = true;
        ScreenSwap.giveUp(ScreenSwap.Kind.MAIN, null, e);
    }

    // ---- the rest

    @Override
    public void tick() {}

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        return super.mouseClicked(fit.toX(x), fit.toY(y), button);
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        boolean used = super.mouseReleased(fit.toX(x), fit.toY(y), button);
        Wood.letGo();
        return used;
    }

    @Override
    public void removed() {
        super.removed();
        if (picture != null) picture.close();
        picture = null;
    }
}
