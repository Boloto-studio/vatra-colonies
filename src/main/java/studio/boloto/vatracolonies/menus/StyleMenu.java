package studio.boloto.vatracolonies.menus;

import com.ldtteam.blockui.BOScreen;
import com.ldtteam.blockui.views.BOWindow;
import com.ldtteam.structurize.client.gui.WindowSwitchPack;
import com.ldtteam.structurize.storage.StructurePackMeta;
import com.ldtteam.structurize.storage.StructurePacks;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import java.io.InputStream;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import studio.boloto.vatracolonies.VatraColonies;
import studio.boloto.vatracolonies.mixin.client.SwitchPackAccess;
import studio.boloto.vatracolonies.plans.Woods;

/**
 * Which style a city starts with: a paper card for each, and a page about it. In place of Structurize's list of packs, wherever that opens.
 * Drawn after dashboard/static/menus/styles.html. The large pictures are the ones the style's makers put in their pack, read from there.
 */
public final class StyleMenu extends MenuScreen {
    /** One pack. @param name what a player would call it, empty if the style has only one; @param crate see data/vatra/supply_crates.json */
    private record Look(String pack, String name, String crate) {}

    /** @param photos the start of our own pictures' names in textures/gui/styles, or empty */
    private record Style(String id, String name, String about, String level, String place, String text, String authors, String made, String photos, List<Look> looks) {}

    private static final List<Style> ALL = List.of(
            new Style("european", "European", "Timber and stone", "Easy", "Forests, by a river",
                    "Timber houses, red roofs and stone castles. The biggest choice of buildings, and a safe first city almost anywhere.",
                    "Carlansor and many MineColonies builders", "Oak and stone, or any wood", "original", List.of(
                    new Look("Minecolonies Original", "original", "256 oak logs, 128 cobblestone"), new Look("Medieval Oak", "medieval oak", "320 oak logs, 64 cobblestone"),
                    new Look("Medieval Spruce", "medieval spruce", "320 spruce logs, 64 cobblestone"), new Look("Medieval Dark Oak", "medieval dark oak", "320 dark oak logs, 64 cobblestone"),
                    new Look("Medieval Birch", "medieval birch", "320 birch logs, 64 cobblestone"))),
            new Style("caledonia", "Caledonia", "Tall town streets", "Medium", "Flat land, packed streets",
                    "Tall houses with black roofs, balconies and flower boxes. Made for narrow streets where every house touches the next.",
                    "Thaylar", "Spruce, cobblestone, diorite", "caledonia", List.of(new Look("Caledonia", "", "192 spruce, 64 oak, 128 cobblestone"))),
            new Style("nordic", "Nordic", "Longhouses, steep roofs", "Hard", "Deep spruce forest",
                    "Halls of the north with carved beams and steep roofs. It takes a lot of spruce, and more with every level.",
                    "Luna, John Reiher", "Spruce", "nordic", List.of(new Look("Nordic Spruce", "", "320 spruce logs, 64 cobblestone"))),
            new Style("shire", "Shire", "Homes under the hill", "Easy", "Green hills",
                    "Small, cosy and cheap. Round doors, gardens and roofs of grass. Some rooms hide under the hill.",
                    "Daddy_P1G, John Reiher and others", "Oak, almost no stone", "shire", List.of(new Look("Shire", "", "320 oak logs, 64 cobblestone"))),
            new Style("colonial", "Colonial", "Brick and white columns", "Easy", "Open plains",
                    "Bright town houses with columns and tidy gardens, next to early factories. Easy to place, but hungry for wood and stone.",
                    "Raycoms, John Reiher, SomeAddons, Thodor12", "Oak, cobblestone", "colonial", List.of(new Look("Colonial", "", "256 oak, 64 spruce, 64 cobblestone"))),
            new Style("fortress", "Fortress", "A city inside its walls", "Hard", "Wide flat land",
                    "One great castle, where every house leans on the wall. Easy on wood, but plan the ground first.",
                    "Aravan", "Dark oak, stone", "fortress", List.of(new Look("Fortress", "", "256 dark oak, 64 oak, 64 cobblestone"))),
            new Style("asian", "Asian", "Curved roofs, pagodas", "Medium", "Cherry groves",
                    "Curved roofs, paper walls and tall pagodas. Every building wants a lot of wood, so start with a forester.",
                    "Thaylar", "Oak", "", List.of(new Look("Pagoda", "", "320 oak logs, 64 cobblestone"))),
            new Style("desert", "Desert", "Sandstone and clay", "Medium", "Deserts, badlands",
                    "Thick walls, shaded yards and flat roofs. Almost no wood, but a mountain of sandstone or terracotta.",
                    "Raycoms, John Reiher, SomeAddons, AravanFox, Moobien", "Sandstone, terracotta", "", List.of(
                    new Look("Desert Oasis", "oasis", "64 oak, 256 sandstone, 64 cobblestone"), new Look("Lost Mesa City", "mesa city", "128 oak, 64 acacia, 128 terracotta"))),
            new Style("jungle", "Jungle", "Houses in the treetops", "Hard", "Jungle, dark forest",
                    "Your whole city hangs in the trees, joined by bridges. You may have to grow some of the trees yourself.",
                    "John Reiher, Raycoms, Pixblockus, Annie, Cugo", "Jungle wood, dark oak", "", List.of(
                    new Look("Jungle Treehouse", "jungle", "320 jungle logs, 64 cobblestone"), new Look("Dark Oak Treehouse", "dark forest", "320 dark oak logs, 64 cobblestone"))),
            new Style("cavern", "Cavern", "A city under the ground", "Hard", "Deep caves",
                    "Halls of stone far below the grass. Pieces must meet exactly, so measure twice. Bring good pickaxes.",
                    "LadyShatana, Luna", "Stone, stone bricks", "", List.of(
                    new Look("Cavern", "cavern", "64 oak, 256 stone, 64 cobblestone"), new Look("Stalactite Caves", "stalactites", "256 oak logs, 128 cobblestone"))));

    private static final int LEFT = 100, RIGHT = 332, TOP = 57, ROOM = 208, PICTURE_W = 416, PICTURE_H = 260;

    @Nullable
    private final Supplier<BOWindow> back;
    private final Predicate<StructurePackMeta> fits;
    private final Map<String, ResourceLocation> pictures = new HashMap<>();
    @Nullable
    private Style open;
    private int shown;
    private long turned = Motion.now();

    StyleMenu(WindowSwitchPack window) {
        super(ScreenSwap.Kind.STYLES, say("title", "Choose a style for your city"), null);
        SwitchPackAccess old = (SwitchPackAccess) (Object) window;
        back = old.vatra$back();
        fits = old.vatra$fits();
    }

    static boolean replaces(Screen screen) {
        return screen instanceof BOScreen window && window.getWindow() instanceof WindowSwitchPack;
    }

    private static Component say(String key, String english, Object... with) {
        return Component.translatableWithFallback("vatracolonies.style." + key, english, with);
    }

    /** The first of a style's packs that can be used here, or nothing. A city that already has one of them keeps it. */
    @Nullable
    private StructurePackMeta pack(Style style) {
        StructurePackMeta now = StructurePacks.selectedPack;
        if (now != null && fits.test(now)) {
            Woods.Choice painted = Woods.split(now.getName());
            String name = painted == null ? now.getName() : painted.style();
            if (style.looks.stream().anyMatch(look -> look.pack.equals(name))) return now;
        }
        for (Look look : style.looks) {
            StructurePackMeta meta = StructurePacks.getStructurePack(look.pack);
            if (meta != null && fits.test(meta)) return meta;
        }
        return null;
    }

    /** What comes with the camp or ship of the pack that would be used. */
    private String crate(Style style) {
        StructurePackMeta meta = pack(style);
        for (Look look : style.looks) if (meta != null && meta.getName().startsWith(look.pack)) return say(style.id + ".crate." + style.looks.indexOf(look), look.crate).getString();
        return say(style.id + ".crate.0", style.looks.get(0).crate).getString();
    }

    // ---------------- pictures ----------------

    private List<String> pictures(Style style) {
        List<String> out = new ArrayList<>();
        for (Look look : style.looks) if (out.size() < 4 && StructurePacks.getStructurePack(look.pack) != null) out.add(look.pack);
        for (int k = 1; k <= 3 && out.size() < 4 && !style.photos.isEmpty(); k++) out.add("#" + style.photos + "_" + k);
        return out;
    }

    /** Ours are ordinary textures. The makers' are large, so they are made smaller once, which also keeps them from flickering. */
    private void picture(GuiGraphics g, String name, int x, int y, int w, int h) {
        g.fill(x - 1, y - 1, x + w + 1, y + h + 1, Art.DARK);
        ResourceLocation texture = name.startsWith("#") ? new ResourceLocation(VatraColonies.MOD_ID, "textures/gui/styles/" + name.substring(1) + ".png")
                : pictures.computeIfAbsent(name, this::load);
        Art.see();
        // the part of the picture that has the frame's shape
        float shape = Math.min((float) PICTURE_W / w, (float) PICTURE_H / h);
        int wide = Math.round(w * shape), tall = Math.round(h * shape);
        g.blit(texture, x, y, w, h, (PICTURE_W - wide) / 2f, (PICTURE_H - tall) / 2f, wide, tall, PICTURE_W, PICTURE_H);
    }

    private ResourceLocation load(String pack) {
        StructurePackMeta meta = StructurePacks.getStructurePack(pack);
        NativeImage small = new NativeImage(PICTURE_W, PICTURE_H, false);
        try (InputStream in = Files.newInputStream(meta.getPath().resolve(meta.getIconPath())); NativeImage full = NativeImage.read(in)) {
            float shape = Math.min((float) full.getWidth() / PICTURE_W, (float) full.getHeight() / PICTURE_H);
            int wide = Math.round(PICTURE_W * shape), tall = Math.round(PICTURE_H * shape);
            full.resizeSubRectTo((full.getWidth() - wide) / 2, (full.getHeight() - tall) / 2, wide, tall, small);
        } catch (Exception e) {
            small.fillRect(0, 0, PICTURE_W, PICTURE_H, 0xFF1B2B45);
            LogUtils.getLogger().warn("Vatra: no picture for the style {}", pack, e);
        }
        DynamicTexture texture = new DynamicTexture(small);
        texture.setFilter(true, false);
        return Minecraft.getInstance().getTextureManager().register("vatra_style", texture);
    }

    @Override
    public void removed() {
        pictures.values().forEach(Minecraft.getInstance().getTextureManager()::release);
        pictures.clear();
    }

    // ---------------- the two pages ----------------

    private void turn(@Nullable Style to) {
        open = to;
        shown = 0;
        turned = Motion.now();
        rebuildWidgets();
    }

    @Override
    protected void build() {
        if (open == null) {
            for (int k = 0; k < ALL.size(); k++) addRenderableWidget(new Card(k, ALL.get(k)));
            addRenderableWidget(new TextButton(270, 321, 100, CommonComponents.GUI_CANCEL, this::leave));
            return;
        }
        List<String> all = pictures(open);
        for (int k = 0; all.size() > 1 && k < all.size(); k++) addRenderableWidget(new Thumb(LEFT + Math.round(k * 53.3f), TOP + 138, all.get(k), k));
        addRenderableWidget(new TextButton(RIGHT, TOP + 222, 72, say("back", "Back"), () -> turn(null)));
        StructurePackMeta meta = pack(open);
        TextButton choose = new TextButton(RIGHT + 80, TOP + 222, 128, say("choose", "Choose this style"), () -> {
            StructurePacks.selectedPack = meta;
            leave();
        }).red(true);
        choose.active = meta != null;
        if (meta == null) choose.tip(say("none", "This style can't be used here."));
        addRenderableWidget(choose);
    }

    /** Back to the window that asked. */
    private void leave() {
        BOWindow to = back == null ? null : back.get();
        if (to == null) minecraft.setScreen(null);
        else to.open();
    }

    @Override
    public void onClose() {
        if (open != null) turn(null);
        else leave();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    protected void behind(GuiGraphics g) {
        g.fillGradient(0, 0, width, height, 0xB0140A05, 0xD0140A05);
    }

    @Override
    protected void below(GuiGraphics g, int mouseX, int mouseY) {
        if (open == null) {
            Art.panel(g, Book.LEATHER, 12, 10, 616, 340);
            String title = getTitle().getString();
            g.pose().pushPose();
            g.pose().translate(320, 21, 0);
            g.pose().scale(2, 2, 1);
            Art.centered(g, title, 0, 0, Art.PALE_GOLD, Art.SHADOW);
            g.pose().popPose();
            Art.centered(g, say("mix", "You can mix styles later, and pick any wood for each building.").getString(), 320, 41, 0xFFF0CAB0, Art.SHADOW);
            return;
        }
        Book.open(g, 74, 33, 492, 294, 320);
        List<String> all = pictures(open);
        if (!all.isEmpty()) picture(g, all.get(Math.min(shown, all.size() - 1)), LEFT, TOP, ROOM, 130);
        int y = TOP + (all.size() > 1 ? 180 : 144);
        Book.line(g, say("crate", "Your first crate"), LEFT, y, Book.RED);
        y = Book.words(g, font.split(Component.literal(crate(open)), ROOM), LEFT, y + 12, Book.INK);
        Book.words(g, font.split(say("crate.text", "It comes with your camp or ship."), ROOM), LEFT, y + 2, Book.SOFT);

        Book.title(g, say(open.id, open.name).getString(), RIGHT, TOP - 2, ROOM);
        Book.words(g, font.split(say("by", "Built by %s", open.authors), ROOM), RIGHT, TOP + 18, Book.SOFT);
        Book.divider(g, RIGHT, TOP + 42, ROOM);
        Book.words(g, font.split(say(open.id + ".text", open.text), ROOM), RIGHT, TOP + 56, Book.INK);
        String[][] facts = {{say("level", "Difficulty").getString(), say("level." + open.level.toLowerCase(java.util.Locale.ROOT), open.level).getString()},
                {say("place", "Best place").getString(), say(open.id + ".place", open.place).getString()}, {say("made", "Made from").getString(), say(open.id + ".made", open.made).getString()}};
        for (int k = 0; k < facts.length; k++) {
            Art.text(g, facts[k][0], RIGHT, TOP + 112 + k * 13, Book.RED, 0);
            Art.text(g, Art.shorten(facts[k][1], ROOM - 62), RIGHT + 62, TOP + 112 + k * 13, Book.INK, 0);
        }
        Component looks = say("wood", "You choose the wood when you place a building.");
        if (open.looks.size() > 1) {
            List<String> names = new ArrayList<>();
            for (Look look : open.looks) names.add(say(open.id + ".look." + names.size(), look.name).getString());
            looks = say("looks", "%s looks to mix: %s. You choose one for each building.", names.size(), String.join(", ", names));
        }
        Book.words(g, font.split(looks, ROOM), RIGHT, TOP + 162, Book.SOFT);
    }

    @Override
    protected float dropped() {
        // a new page comes up a little from below
        return open == null ? 0 : (1 - Motion.settle(Motion.part(turned, 0, 260))) * 14;
    }

    /** A style on its sheet of paper. They come up one after another. */
    private final class Card extends Wood {
        private final int at;
        private final Style style;

        Card(int at, Style style) {
            super(28 + at % 5 * 118, 55 + at / 5 * 131, 112, 126, say(style.id, style.name), () -> turn(style));
            this.at = at;
            this.style = style;
        }

        @Override
        protected boolean lifts() {
            return false;
        }

        @Override
        protected void draw(GuiGraphics g, int mouseX, int mouseY) {
            float in = Motion.part(turned, at * 35, 280);
            if (in <= 0) return;
            g.pose().translate(0, Art.snap((1 - Motion.settle(in)) * 40 - (lit() && !Motion.still() ? 3 : 0)), 0);
            Art.panel(g, Art.PAPER, 0, 0, width, height);
            picture(g, style.looks.get(0).pack, 9, 9, 94, 58);
            g.pose().pushPose();
            if (lit()) {
                String name = getMessage().getString();
                float scale = font.width(name) * 2 <= 100 ? 2 : 1;
                g.pose().translate(9, scale == 2 ? 74 : 79, 0);
                g.pose().scale(scale, scale, 1);
                Art.text(g, name, 0, 0, Book.RED, 0);
            } else Book.title(g, getMessage().getString(), 9, 74, 100);
            g.pose().popPose();
            Book.words(g, font.split(say(style.id + ".about", style.about), 96), 9, 93, Book.SOFT);
        }
    }

    private final class Thumb extends Wood {
        private final String name;
        private final int at;

        Thumb(int x, int y, String name, int at) {
            super(x, y, 48, 30, say("picture", "Picture %s", at + 1), () -> shown = at);
            this.name = name;
            this.at = at;
        }

        @Override
        protected boolean lifts() {
            return false;
        }

        @Override
        protected void draw(GuiGraphics g, int mouseX, int mouseY) {
            if (shown == at || lit()) g.fill(-2, -2, width + 2, height + 2, 0xFFE0AC48);
            picture(g, name, 0, 0, width, height);
        }
    }
}
