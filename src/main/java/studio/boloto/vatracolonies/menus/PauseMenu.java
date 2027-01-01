package studio.boloto.vatracolonies.menus;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.GenericDirtMessageScreen;
import net.minecraft.client.gui.screens.OptionsScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.ShareToLanScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.achievement.StatsScreen;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.client.gui.screens.social.SocialInteractionsScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;
import studio.boloto.vatracolonies.Network;
import studio.boloto.vatracolonies.client.TitleNames;
import studio.boloto.vatracolonies.menu.CharacterView;
import studio.boloto.vatracolonies.menu.SkinScreen;
import studio.boloto.vatracolonies.menu.Stances;
import studio.boloto.vatracolonies.report.ReportScreen;
import studio.boloto.vatracolonies.skills.Titles;

/** The pause menu: the usual buttons on the left, the character with its title and armour in the middle, paths and the pack's screens on the right. */
final class PauseMenu extends MenuScreen implements studio.boloto.vatracolonies.deck.PadSpots {
    private static final int MIDDLE = 206, LIST_X = MIDDLE + 40, LIST_Y = 68, LIST_W = 120, LIST_ROW = 14, LIST_ROWS = 14;
    private static final EquipmentSlot[] ARMOUR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final String[] ARMOUR_NAMES = {"helmet", "chestplate", "leggings", "boots"};

    /** A slot that only shows what is worn. */
    private record Worn(int x, int y, Component name, ItemStack stack) {}

    private record Coming(Wood button, float fromX, int turn) {}

    private final Player player = Minecraft.getInstance().player;
    private final CharacterView character = new CharacterView(Stances.of(TitleNames.own().chosen()));
    private final int rewards = OtherMods.questRewards(player);
    private List<Paths.Path> paths = Paths.all();
    private final List<Coming> coming = new ArrayList<>();
    private final List<Wood> rising = new ArrayList<>();
    private boolean picking;
    private int scroll;
    @Nullable
    private Component notice;
    private long noticed;

    PauseMenu() {
        super(ScreenSwap.Kind.PAUSE, text("paused"), null);
    }

    static Component text(String key, Object... with) {
        return Component.translatable("vatracolonies.menus." + key, with);
    }

    // ---- buttons

    @Override
    protected void build() {
        coming.clear();
        boolean host = minecraft.hasSingleplayerServer(), alone = host && !minecraft.getSingleplayerServer().isPublished();
        left(0, 68, new TextButton(26, 68, 160, text("back_to_game"), this::onClose));
        left(1, 97, new TextButton(26, 97, 160, text("settings"), () -> minecraft.setScreen(new OptionsScreen(this, minecraft.options))));
        left(2, 126, new TextButton(26, 126, 160, text("achievements"), () -> minecraft.setScreen(new AdvancementsScreen(minecraft.player.connection.getAdvancements()))));
        left(3, 155, new TextButton(26, 155, 160, text("stats"), () -> minecraft.setScreen(ScreenSwap.isBroken(ScreenSwap.Kind.STATS) ? new StatsScreen(this, minecraft.player.getStats()) : new StatsBook(this))).tip(text("stats.tip")));
        left(4, 184, alone ? new TextButton(26, 184, 160, text("invite"), () -> minecraft.setScreen(new ShareToLanScreen(this))).tip(text("invite.tip"))
                : new TextButton(26, 184, 160, text("players"), () -> minecraft.setScreen(new SocialInteractionsScreen())).tip(text("players.tip")));
        left(5, 213, new TextButton(26, 213, 160, text("report"), () -> minecraft.setScreen(new ReportScreen())));
        if (OtherMods.has("jei") && MenusConfig.guideOn()) left(6, 242, new TextButton(26, 242, 160, text("guide"), () -> studio.boloto.vatracolonies.guide.GuideScreen.open(this)).tip(text("guide.tip")));
        left(7, 279, new TextButton(26, 279, 160, text(minecraft.isLocalServer() ? "save_and_quit" : "disconnect"), this::leave).red(true));

        rising.clear();
        rising.add(addRenderableWidget(new TitleLine()));
        rising.add(addRenderableWidget(new TextButton(MIDDLE + 50, 304, 100, text("change_look"), () -> minecraft.setScreen(new SkinScreen())).tip(text("change_look.tip"))));

        int row = 0;
        for (Paths.Path path : paths) right(0, new PathLine(path, 83 + row++ * 20));
        int points = paths.stream().mapToInt(Paths.Path::points).sum();
        Component spend = points <= 0 ? text("skill_trees") : points == 1 ? text("spend.one") : text("spend", points);
        TextButton trees = new TextButton(452, 198, 136, spend, () -> opened(OtherMods.skills(null))).red(points > 0);
        trees.active = OtherMods.has("puffish_skills");
        right(1, trees.tip(OtherMods.withKey(text("skill_trees"), "key.puffish_skills.open")));

        tile(0, "quest", "quests", "ftbquests", "key.ftbquests.quests", OtherMods::quests).count(() -> rewards);
        tile(1, "map", "map", "xaeroworldmap", "gui.xaero_open_map", () -> OtherMods.press("gui.xaero_open_map"));
        tile(2, "city", "city", "minecolonies", null, () -> {
            if (!OtherMods.city(player)) say(text("city.none"));
            return true;
        });
        tile(3, "faction", "faction", "recruits", null, () -> OtherMods.factions(player));
        TileButton party = tile(4, "party", "party", null, null, () -> {
            minecraft.setScreen(new PartyBook(this));
            return true;
        });
        // alone in a world there is nobody to invite
        party.active = !alone;
        party.tip(alone ? text("party.alone") : text("party"));
        tile(5, "ring", "jewels", "curios", "key.curios.open.desc", () -> OtherMods.press("key.curios.open.desc"));
        tile(6, "beast", "encyclopedia", null, null, () -> {
            if (ScreenSwap.isBroken(ScreenSwap.Kind.ENCYCLOPEDIA)) return OtherMods.bestiary();
            minecraft.setScreen(new Encyclopedia(this));
            return true;
        });
        tile(7, "horse", "mounts", "kindred", "key.kindred.open_roster", () -> OtherMods.press("key.kindred.open_roster"));
        move();
    }

    private void left(int turn, int y, TextButton button) {
        coming.add(new Coming(addRenderableWidget(button), -200, turn));
    }

    private void right(int turn, Wood button) {
        coming.add(new Coming(addRenderableWidget(button), 260, turn));
    }

    private TileButton tile(int k, String icon, String name, @Nullable String mod, @Nullable String key, BooleanSupplier open) {
        Component label = text(name);
        TileButton tile = new TileButton(443 + k % 4 * 48, 234 + k / 4 * 48, icon, label, () -> opened(open.getAsBoolean())).named();
        tile.active = mod == null || OtherMods.has(mod);
        tile.tip(!tile.active ? text("missing", label) : key == null ? label : OtherMods.withKey(label, key));
        right(2 + k, tile);
        return tile;
    }

    /** Points spent in the skill book arrive from the server a moment after this menu is back. */
    @Override
    public void tick() {
        super.tick();
        List<Paths.Path> now = Paths.all();
        if (now.equals(paths)) return;
        paths = now;
        rebuildWidgets();
    }

    private void opened(boolean worked) {
        if (!worked) say(text("failed"));
    }

    private void say(Component what) {
        notice = what;
        noticed = Motion.now();
    }

    private void leave() {
        minecraft.getReportingContext().draftReportHandled(minecraft, this, () -> {
            boolean local = minecraft.isLocalServer();
            minecraft.level.disconnect();
            if (local) minecraft.clearLevel(new GenericDirtMessageScreen(Component.translatable("menu.savingLevel")));
            else minecraft.clearLevel();
            minecraft.setScreen(new TitleScreen());
        }, true);
    }

    // ---- drawing

    /** Buttons come in from the sides, one after another. */
    private void move() {
        for (Coming c : coming) c.button.shiftX = c.fromX * (1 - Motion.settle(Motion.part(born, c.turn * 45, 340)));
        for (Wood button : rising) button.shiftY = rise();
    }

    private float rise() {
        return Art.snap(60 * (1 - Motion.settle(Motion.part(born, 0, 400))));
    }

    @Override
    protected void behind(GuiGraphics g) {
        g.fill(0, 0, width, height, 0x40000000);
        float half = width * .45f;
        Art.across(g, 0, 0, half, height, 0xE6140A05, 0x66140A05);
        Art.across(g, half, 0, width, height, 0x66140A05, 0xD9140A05);
    }

    @Override
    protected void below(GuiGraphics g, int mouseX, int mouseY) {
        move();
        String title = TitleNames.own().chosen();
        character.set(Stances.of(title));
        Art.text(g, getTitle().getString(), 28, 52, Art.SAND, Art.SHADOW);

        float rise = rise();
        g.pose().pushPose();
        g.pose().translate(0, rise, 0);
        TextButton.board(g, MIDDLE + 30, 32, 140);
        Art.centered(g, Art.shorten(player.getGameProfile().getName(), 104), MIDDLE + 100, 38, Art.PALE_GOLD, 0xFF3A2A20);
        Art.shadow(g, MIDDLE + 40, 262, 120, 26);
        g.pose().popPose();
        if (minecraft.player != null) {
            float k = fit.scale();
            character.draw(g, minecraft.player, fit.x() + MIDDLE * k, fit.y() + (66 + rise) * k, 200 * k, 230 * k, (mouseX - 306) / 7f, (mouseY - 130) / 9f, Motion.still());
        }
        if (character.glows() && !Motion.still()) runes(g);
        for (Worn worn : worn()) {
            Art.picture(g, Art.SLOT, worn.x, worn.y, 18, 18);
            if (!worn.stack.isEmpty()) g.renderItem(worn.stack, worn.x + 1, worn.y + 1);
            if (!worn.stack.isEmpty()) g.renderItemDecorations(font, worn.stack, worn.x + 1, worn.y + 1);
        }

        int in = Math.round(260 * (1 - Motion.settle(Motion.part(born, 0, 340))));
        Art.panel(g, Art.PAPER, 424 + in, 44, 192, 148);
        Art.text(g, text("paths").getString(), 440 + in, 56, Art.INK, 0);
        Art.picture(g, Art.DIVIDER, 440 + in, 68, 160, 9);
        if (paths.isEmpty()) Art.text(g, text("paths.none").getString(), 441 + in, 86, 0xFF845937, 0);
    }

    /** Small lights that rise from the book. */
    private void runes(GuiGraphics g) {
        float[] xs = {90, 104, 113, 97, 121}, ahead = {0, .7f, 1.5f, 2.1f, 2.6f};
        for (int i = 0; i < xs.length; i++) {
            float t = ((Motion.now() - born) / 1000f + ahead[i]) % 3 / 3, light = t < .2f ? t / .2f : 1 - (t - .2f) / .8f;
            int alpha = (int) (light * 255) << 24;
            if (light < .05f) continue;
            int x = Math.round(MIDDLE + xs[i] + 4 * t), y = Math.round(186 - 52 * t);
            g.fill(x - 1, y - 1, x + 4, y + 4, (int) (light * 0xAA) << 24 | 0x6A4CC0);
            g.fill(x, y, x + 3, y + 3, alpha | (i % 2 == 0 ? 0x9BE8FF : 0xD9B8FF));
        }
    }

    private List<Worn> worn() {
        List<Worn> all = new ArrayList<>();
        for (int k = 0; k < 4; k++) all.add(new Worn(MIDDLE + 8, 108 + k * 24, text("slot." + ARMOUR_NAMES[k]), player.getItemBySlot(ARMOUR[k])));
        if (OtherMods.has("curios")) Jewels.add(player, all);
        return all;
    }

    private static final class Jewels { // only loaded when Curios is there
        static void add(Player player, List<Worn> all) {
            top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(player).ifPresent(worn -> {
                String[] slots = {"ring", "necklace", "ring", "belt"}, names = {"ring", "necklace", "second_ring", "belt"};
                for (int k = 0; k < 4; k++) {
                    int row = k, at = k == 2 ? 1 : 0;
                    worn.getStacksHandler(slots[k]).filter(slot -> slot.getSlots() > at)
                            .ifPresent(slot -> all.add(new Worn(MIDDLE + 174, 108 + row * 24, text("slot." + names[row]), slot.getStacks().getStackInSlot(at))));
                }
            });
        }
    }

    @Override
    protected Component tipAt(int mouseX, int mouseY) {
        for (Worn worn : worn()) {
            if (mouseX < worn.x || mouseY < worn.y || mouseX >= worn.x + 18 || mouseY >= worn.y + 18) continue;
            return worn.stack.isEmpty() ? worn.name : worn.stack.getHoverName();
        }
        return null;
    }

    @Override
    protected void above(GuiGraphics g, int mouseX, int mouseY) {
        if (picking) list(g, mouseX, mouseY);
        if (notice == null || Motion.now() - noticed > 5000) return;
        int w = Math.min(300, font.width(notice)) + 16;
        tip(g, fit, notice, 516 - w / 2 - 8, 348);
    }

    // ---- the title

    private static Component titleText(String id) {
        return id.equals(Titles.NONE) ? text("title.none") : Titles.text(id);
    }

    private static List<String> choices() {
        List<String> all = new ArrayList<>(TitleNames.own().earned());
        all.add(Titles.NONE);
        return all;
    }

    private void list(GuiGraphics g, int mouseX, int mouseY) {
        List<String> choices = choices();
        int rows = Math.min(LIST_ROWS, choices.size()), h = rows * LIST_ROW + 2, over = choiceAt(mouseX, mouseY);
        g.pose().pushPose();
        g.pose().translate(0, 0, 300); // above the items in the slots
        g.fill(LIST_X, LIST_Y, LIST_X + LIST_W, LIST_Y + h, 0xFF936946);
        g.fill(LIST_X + 1, LIST_Y + 1, LIST_X + LIST_W - 1, LIST_Y + h - 1, Art.DARK);
        for (int row = 0; row < rows; row++) {
            int k = row + scroll, y = LIST_Y + 1 + row * LIST_ROW;
            if (k == over) g.fill(LIST_X + 1, y, LIST_X + LIST_W - 1, y + LIST_ROW, 0xFF683F23);
            Art.centered(g, Art.shorten(titleText(choices.get(k)).getString(), LIST_W - 8), LIST_X + LIST_W / 2f, y + 3, choices.get(k).equals(TitleNames.own().chosen()) ? Art.GOLD : 0xFFF0CAB0, 0);
        }
        if (choices.size() > rows) {
            int bar = Math.max(8, (h - 2) * rows / choices.size()), at = (h - 2 - bar) * scroll / (choices.size() - rows);
            g.fill(LIST_X + LIST_W - 3, LIST_Y + 1 + at, LIST_X + LIST_W - 1, LIST_Y + 1 + at + bar, 0xFFE0AC48);
        }
        g.pose().popPose();
    }

    /** @return the number of the title under the mouse, or -1 */
    private int choiceAt(double x, double y) {
        int row = (int) Math.floor((y - LIST_Y - 1) / LIST_ROW), rows = Math.min(LIST_ROWS, choices().size());
        return x >= LIST_X && x < LIST_X + LIST_W && row >= 0 && row < rows ? row + scroll : -1;
    }

    boolean picking() {
        return picking;
    }

    @Override
    public void padSpots(Out out) {
        if (picking) for (int row = 0; row < Math.min(LIST_ROWS, choices().size()); row++) out.add(LIST_X + 1, LIST_Y + 1 + row * LIST_ROW, LIST_W - 5, LIST_ROW);
    }

    private void choose(String id) {
        TitleNames.received(new Network.TitleList(TitleNames.own().earned(), id, TitleNames.own().look())); // the server says the same in a moment, or corrects it
        Network.sendToServer(new Network.ChooseTitle(id));
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (picking) {
            int at = choiceAt(fit.toX(x), fit.toY(y));
            picking = false;
            if (at >= 0) {
                choose(choices().get(at));
                minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1));
                return true;
            }
            if (fit.toY(y) >= 54 && fit.toY(y) < 67 && fit.toX(x) >= MIDDLE + 30 && fit.toX(x) < MIDDLE + 170) return true; // the title itself closes its list
        }
        return super.mouseClicked(x, y, button);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double amount) {
        if (!picking) return super.mouseScrolled(x, y, amount);
        scroll = Math.max(0, Math.min(choices().size() - Math.min(LIST_ROWS, choices().size()), scroll - (int) Math.signum(amount)));
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (picking && key == GLFW.GLFW_KEY_ESCAPE) {
            picking = false;
            return true;
        }
        if (picking && (key == GLFW.GLFW_KEY_UP || key == GLFW.GLFW_KEY_DOWN)) {
            List<String> choices = choices();
            int at = Math.floorMod(choices.indexOf(TitleNames.own().chosen()) + (key == GLFW.GLFW_KEY_UP ? -1 : 1), choices.size());
            choose(choices.get(at));
            scroll = Math.max(Math.min(scroll, at), at - LIST_ROWS + 1);
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    /** The title under the name; opens the list of earned ones. */
    private final class TitleLine extends Wood {
        TitleLine() {
            super(MIDDLE + 30, 54, 140, 13, titleText(TitleNames.own().chosen()), () -> {
                picking = !picking;
                scroll = 0;
            });
            tip(text(TitleNames.own().earned().isEmpty() ? "title.how" : "title.change"));
        }

        @Override
        protected void draw(GuiGraphics g, int mouseX, int mouseY) {
            setMessage(titleText(TitleNames.own().chosen()));
            String title = Art.shorten(getMessage().getString(), width - 14);
            int w = font.width(title), x = (width - w - 11) / 2, color = lit() ? Art.PALE_GOLD : Art.GOLD;
            Art.text(g, title, x, 2, color, Art.SHADOW);
            for (int i = 0; i < 3; i++) g.fill(x + w + 5 + i, 5 + i, x + w + 11 - i, 6 + i, color);
        }
    }

    // ---- a path

    /** One path: its picture, name, level and the way to the next one. Opens its tree. */
    private final class PathLine extends Wood {
        private final Paths.Path path;

        PathLine(Paths.Path path, int y) {
            super(441, y, 158, 19, path.name(), () -> opened(OtherMods.skills(path.id())));
            this.path = path;
            tip(path.points() <= 0 ? text("path.tip") : path.points() == 1 ? text("path.point") : text("path.points", path.points()));
        }

        @Override
        protected void draw(GuiGraphics g, int mouseX, int mouseY) {
            if (lit()) g.fill(-2, -1, width + 2, 18, 0xFFFFE9D6);
            icon(g);
            String level = Integer.toString(path.level());
            Art.text(g, Art.shorten(getMessage().getString(), width - 25 - font.width(level)), 21, 0, Art.INK, 0);
            Art.text(g, level, width - font.width(level), 0, Art.WAX, 0);
            g.fill(20, 9, width + 1, 16, 0xFF845937);
            g.fill(21, 10, width, 15, Art.DARK);
            int full = Math.round(path.share() * (width - 23));
            g.fill(22, 11, 22 + full, 12, Art.GOLD);
            g.fill(22, 12, 22 + full, 14, 0xFFB22520);
        }

        private void icon(GuiGraphics g) {
            ItemStack stack = PathIcons.of(path.id());
            if (!stack.isEmpty()) g.renderFakeItem(stack, 0, 0);
        }
    }

    static final class PathIcons {
        static ItemStack of(ResourceLocation path) {
            ResourceLocation item = switch (path.getPath()) {
                case "hutsul" -> new ResourceLocation("slavicarmory", "steel_rus_axe");
                case "kozak" -> new ResourceLocation("minecolonies", "iron_scimitar");
                case "plastun" -> new ResourceLocation("magistuarmory", "longbow");
                case "molfar" -> new ResourceLocation("irons_spellbooks", "druidic_spell_book");
                default -> new ResourceLocation("create", "precision_mechanism");
            };
            return new ItemStack(net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(item));
        }
    }
}
