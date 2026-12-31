package studio.boloto.vatracolonies.menus;

import com.ldtteam.structurize.Network;
import com.ldtteam.structurize.blocks.interfaces.IRequirementsBlueprintAnchorBlock;
import com.ldtteam.structurize.blueprints.v1.Blueprint;
import com.ldtteam.structurize.client.ModKeyMappings;
import com.ldtteam.structurize.client.gui.WindowExtendedBuildTool;
import com.ldtteam.structurize.network.messages.BuildToolPlacementMessage;
import com.ldtteam.structurize.network.messages.BuildToolPlacementMessage.HandlerType;
import com.ldtteam.structurize.network.messages.SyncPreviewCacheToServer;
import com.ldtteam.structurize.storage.ISurvivalBlueprintHandler;
import com.ldtteam.structurize.storage.StructurePackMeta;
import com.ldtteam.structurize.storage.StructurePacks;
import com.ldtteam.structurize.storage.SurvivalBlueprintHandlers;
import com.ldtteam.structurize.storage.rendering.RenderingCache;
import com.ldtteam.structurize.storage.rendering.types.BlueprintPreviewData;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Future;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;
import studio.boloto.vatracolonies.mixin.client.BuildToolAccess;
import studio.boloto.vatracolonies.mixin.client.BuildWindowAccess;
import studio.boloto.vatracolonies.plans.Catalogue;
import studio.boloto.vatracolonies.plans.Catalogue.Building;
import studio.boloto.vatracolonies.plans.Catalogue.Plan;
import studio.boloto.vatracolonies.plans.Woods;

/**
 * Where buildings are chosen and placed: what, in which style, which variant and which wood. The city mod's own window is kept behind it,
 * because that knows where the building goes and what may be built. Drawn after dashboard/static/menus/build.html.
 */
public final class BuildMenu extends MenuScreen {
    private enum Page { CATEGORIES, BUILDINGS, PIECES, DESIGN, PLACE }

    private static final String PREVIEW = "blueprint";
    private static final int X = 31, Y = 40, WIDE = 208, PANEL = 265, ROWS = 11, BAR = 313;

    // what was chosen stays for the next building
    private static Page page = Page.CATEGORIES;
    private static int category, level = 1, scroll;
    @Nullable
    private static Building building;
    @Nullable
    private static Plan plan;
    private static String wood = "";
    /** Whether the player picked the wood, rather than the design. */
    private static boolean picked;

    private final WindowExtendedBuildTool tool;
    @Nullable
    private Future<Blueprint> loading;
    private String shown = "";
    private boolean city;
    /** The book makes room once there is something to look at: how far it is down, from 0 to 1, and since when the mouse is away from it. */
    private float down;
    private long away, moved;
    private static final int DUCK = 288;

    BuildMenu(WindowExtendedBuildTool tool) {
        super(ScreenSwap.Kind.BUILD, say("what", "What to build?"), null);
        this.tool = tool;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.player.getMainHandItem().getItem() instanceof BlockItem held) startWith(held.getBlock());
        if (preview().getBlueprint() == null && plan != null) load();
        else if (page == Page.PLACE) page = Page.DESIGN;
    }

    static boolean replaces(Screen screen) {
        return screen instanceof com.ldtteam.blockui.BOScreen window && window.getWindow() instanceof WindowExtendedBuildTool tool
                && ((BuildToolAccess) (Object) tool).vatra$chooser() == null;
    }

    /** Someone with a hut in their hand wants to build that one. */
    private void startWith(Block block) {
        String id = String.valueOf(ForgeRegistries.BLOCKS.getKey(block));
        if (building != null && building.hut().equals(id)) return;
        var all = Catalogue.get().categories();
        for (int k = 0; k < all.size(); k++) for (Building b : all.get(k).buildings()) {
            if (!b.hut().equals(id)) continue;
            category = k;
            open(b);
            return;
        }
    }

    private static Component say(String key, String english, Object... with) {
        return Component.translatableWithFallback("vatracolonies.build." + key, english, with);
    }

    private static String name(String english) {
        return Component.translatableWithFallback("vatracolonies.build." + english.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_"), english).getString();
    }

    private static BlueprintPreviewData preview() {
        return RenderingCache.getOrCreateBlueprintPreviewData(PREVIEW);
    }

    // ---------------- choosing ----------------

    private void go(Page to) {
        page = to;
        rebuildWidgets();
    }

    private void open(Building b) {
        Plan last = plan;
        building = b;
        String picked = StructurePacks.selectedPack == null ? "" : StructurePacks.selectedPack.getName(); // what was picked for the city, or the last building's
        Woods.Choice painted = Woods.split(picked);
        String city = painted == null ? picked : painted.style();
        // the same style as before where there is one. The Medieval packs share most designs: those are listed once, in oak, and painted
        String medieval = medieval(last == null ? city : last.pack(), last != null ? this.picked ? wood : null : painted == null ? null : painted.wood());
        Plan start = b.plans().stream().filter(p -> p.pack().equals(medieval)).findFirst()
                .or(() -> b.plans().stream().filter(p -> last != null && p.pack().equals(last.pack())).findFirst())
                .or(() -> b.plans().stream().filter(p -> !medieval.isEmpty() && p.pack().equals("Medieval Oak")).findFirst())
                .or(() -> b.plans().stream().filter(p -> last != null && p.style() == last.style()).findFirst())
                .or(() -> b.plans().stream().filter(p -> last == null && p.pack().equals(city)).findFirst()).orElse(b.plans().get(0));
        choose(start, last != null && last.pack().equals(start.pack()));
        if (start.pack().equals("Medieval Oak") && !medieval.isEmpty()) paintOnly(medieval.substring(9).toLowerCase(Locale.ROOT).replace(' ', '_'));
        else if (last == null && painted != null && start.pack().equals(city) && !start.wood().isEmpty()) paintOnly(painted.wood());
        scroll = 0;
        page = b.many() ? Page.PIECES : Page.DESIGN;
    }

    private void choose(Plan p, boolean keepWood) {
        plan = p;
        if (!keepWood || !picked || p.wood().isEmpty()) {
            wood = p.wood();
            if (!keepWood) picked = false;
        }
        if (!p.levels().contains(level)) level = p.levels().get(0);
        load();
    }

    private void paint(String to) {
        paintOnly(to);
        rebuildWidgets();
    }

    private void paintOnly(String to) {
        wood = to;
        picked = plan != null && !to.equals(plan.wood());
        load();
    }

    /** "Medieval Dark Oak" for a Medieval style that isn't the oak one, by its name or by the wood picked for the oak one. Otherwise empty. */
    private static String medieval(String pack, @Nullable String wood) {
        if (pack.equals("Medieval Oak") && wood != null) pack = switch (wood) {
            case "dark_oak" -> "Medieval Dark Oak";
            case "spruce" -> "Medieval Spruce";
            case "birch" -> "Medieval Birch";
            default -> "";
        };
        return pack.startsWith("Medieval ") && !pack.equals("Medieval Oak") && !pack.contains("(") ? pack : "";
    }

    /** The style's name with the wood in it, which every building keeps. */
    private static String pack() {
        return plan.wood().isEmpty() || wood.equals(plan.wood()) ? plan.pack() : Woods.join(plan.pack(), wood);
    }

    private void load() {
        shown = pack();
        StructurePackMeta style = StructurePacks.getStructurePack(shown);
        if (style == null) return;
        StructurePacks.selectedPack = style;
        loading = StructurePacks.getBlueprintFuture(shown, plan.file(level));
    }

    private void show(@Nullable Blueprint blueprint) {
        if (blueprint == null) return;
        preview().setBlueprint(blueprint);
        if (preview().getPos() != null) ((BuildWindowAccess) (Object) tool).vatra$toGround();
    }

    @Override
    public void tick() {
        if (loading != null && loading.isDone()) {
            Future<Blueprint> done = loading;
            loading = null;
            try {
                show(done.get());
            } catch (Exception e) {
                com.mojang.logging.LogUtils.getLogger().error("Vatra: could not show the plan {} of {}", plan == null ? "" : plan.path(), shown, e);
            }
            rebuildWidgets();
        }
        if (city != CityView.on()) {
            city = !city;
            rebuildWidgets();
        }
    }

    /** What still stops the player from building this, or nothing. */
    @Nullable
    private Component missing(Block block) {
        if (minecraft.player == null || minecraft.player.isCreative() || !(block instanceof IRequirementsBlueprintAnchorBlock rules)) return null;
        BlockPos at = preview().getPos() == null ? minecraft.player.blockPosition() : preview().getPos();
        List<?> all = rules.getRequirements(minecraft.level, at, minecraft.player);
        return all.isEmpty() ? null : Component.literal(((Component) all.get(0)).getString());
    }

    @Nullable
    private Component missing(Building b) {
        if (b.plans().isEmpty()) return say("none", "There's no design for this yet.");
        Block hut = b.hut().isEmpty() ? null : ForgeRegistries.BLOCKS.getValue(new ResourceLocation(b.hut()));
        return hut == null ? null : missing(hut);
    }

    // ---------------- placing ----------------

    private record Way(Component name, HandlerType type, String id) {}

    private List<Way> ways() {
        List<Way> out = new ArrayList<>();
        Blueprint blueprint = preview().getBlueprint();
        if (blueprint == null || preview().getPos() == null) return out;
        if (minecraft.player.isCreative()) {
            out.add(new Way(say("whole", "Place it finished"), HandlerType.Complete, ""));
            out.add(new Way(say("pretty", "Finished, without filler blocks"), HandlerType.Pretty, ""));
        }
        for (Object handler : SurvivalBlueprintHandlers.getMatchingHandlers(blueprint, minecraft.level, minecraft.player, preview().getPos(), preview().getPlacementSettings())) {
            ISurvivalBlueprintHandler h = (ISurvivalBlueprintHandler) handler;
            out.add(new Way(h.getDisplayName(), HandlerType.Survival, h.getId()));
        }
        return out;
    }

    private void build_() {
        List<Way> ways = ways();
        if (plan == null || loading != null || ways.isEmpty() || building != null && missing(building) != null) {
            com.ldtteam.structurize.api.util.Utils.playErrorSound(minecraft.player);
        } else if (ways.size() == 1) {
            place(ways.get(0));
        } else {
            go(Page.PLACE);
        }
    }

    private void place(Way way) {
        if (way.type == HandlerType.Survival && plan.levels().contains(1) && level != 1) {
            level = 1; // the other levels are only there to look at: builders start with the first
            loading = null;
            show(StructurePacks.getBlueprint(pack(), plan.file(1)));
        }
        BlueprintPreviewData data = preview();
        Network.getNetwork().sendToServer(new BuildToolPlacementMessage(way.type, way.id, pack(), plan.file(level), data.getPos(),
                data.getRotationMirror().rotation(), data.getRotationMirror().mirror()));
        page = Page.DESIGN;
        if (way.type == HandlerType.Survival) cancel();
        else rebuildWidgets();
    }

    private void cancel() {
        BlueprintPreviewData data = RenderingCache.removeBlueprint(PREVIEW);
        if (data != null) {
            data.setBlueprint(null);
            data.setPos(BlockPos.ZERO);
            Network.getNetwork().sendToServer(new SyncPreviewCacheToServer(data));
        }
        page = Page.CATEGORIES;
        plan = null;
        building = null;
        minecraft.setScreen(null);
    }

    // ---------------- the window ----------------

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    protected void build() {
        List<Catalogue.Category> all = Catalogue.get().categories();
        switch (page) {
            case CATEGORIES -> {
                for (int k = 0; k < all.size(); k++) {
                    int to = k;
                    addRenderableWidget(new Tile(X + k % 2 * 106, Y + 32 + k / 2 * 50, 102, 47, name(all.get(k).name()), all.get(k).icon(), false, null, () -> {
                        category = to;
                        go(Page.BUILDINGS);
                    }));
                }
            }
            case BUILDINGS -> {
                List<Building> list = all.get(category).buildings();
                for (int k = 0; k < list.size(); k++) {
                    Building b = list.get(k);
                    Tile tile = new Tile(X + k % 2 * 106, Y + 47 + k / 2 * 30, 102, 27, name(b.name()), b.icon(), b == building, missing(b), () -> {
                        open(b);
                        rebuildWidgets();
                    });
                    tile.active = !b.plans().isEmpty();
                    addRenderableWidget(tile);
                }
                back(Page.CATEGORIES);
            }
            case PIECES -> {
                pickers();
                List<Plan> pieces = pieces();
                scroll = Math.max(0, Math.min(scroll, pieces.size() - ROWS));
                for (int k = scroll; k < Math.min(pieces.size(), scroll + ROWS); k++) {
                    Plan p = pieces.get(k);
                    addRenderableWidget(new Book.Row(X, Y + 110 + (k - scroll) * 15, WIDE - 8, 14, Component.literal(p.name()), p == plan,
                            (g, w, h) -> Art.text(g, Art.shorten(p.name(), w - 8), 4, 3, Book.INK, 0), () -> {
                        choose(p, true);
                        go(Page.DESIGN);
                    }));
                }
                back(Page.BUILDINGS);
            }
            case DESIGN -> design();
            case PLACE -> {
                List<Way> ways = ways();
                for (int k = 0; k < ways.size(); k++) {
                    Way way = ways.get(k);
                    addRenderableWidget(new TextButton(X, Y + 50 + k * 24, WIDE, way.name, () -> place(way)));
                }
                back(Page.DESIGN);
            }
        }
        tools();
    }

    private void back(Page to) {
        addRenderableWidget(new Link(X + 176, Y + 3, say("back", "Back"), () -> go(to)));
    }

    /** All plans of the shown variant's own style, for collections. */
    private static List<Plan> pieces() {
        return building.plans().stream().filter(p -> p.style() == plan.style() && p.of().equals(plan.of())).toList();
    }

    /** What the variant arrows go through: single designs, or whole collections. */
    private static List<Plan> variants() {
        List<Plan> out = new ArrayList<>();
        for (Plan p : building.in(plan.style())) if (!building.many() || out.stream().noneMatch(o -> o.of().equals(p.of()))) out.add(p);
        return out;
    }

    private static int variant() {
        List<Plan> all = variants();
        for (int k = 0; k < all.size(); k++) if (all.get(k) == plan || building.many() && all.get(k).of().equals(plan.of())) return k;
        return 0;
    }

    private void pickers() {
        arrows(45, step -> {
            int styles = Catalogue.get().styles().size(), to = plan.style();
            do to = Math.floorMod(to + step, styles); while (building.in(to).isEmpty()); // only styles that have this building
            choose(building.in(to).get(0), to == plan.style());
        }, Catalogue.get().styles().stream().filter(s -> !building.in(Catalogue.get().styles().indexOf(s)).isEmpty()).count() > 1);
        List<Plan> all = variants();
        arrows(82, step -> {
            Plan to = all.get(Math.floorMod(variant() + step, all.size()));
            choose(to, false);
            scroll = 0;
        }, all.size() > 1);
    }

    private void arrows(int y, java.util.function.IntConsumer step, boolean more) {
        for (int side = 0; side < 2; side++) {
            int by = side == 0 ? -1 : 1;
            Small arrow = new Small(X + side * 192, Y + y, 16, 18, side == 0 ? "left" : "right", say(side == 0 ? "previous" : "next", side == 0 ? "Previous" : "Next"), false, () -> {
                step.accept(by);
                rebuildWidgets();
            });
            arrow.tip = null;
            arrow.active = more;
            addRenderableWidget(arrow);
        }
    }

    private void design() {
        pickers();
        if (!plan.wood().isEmpty()) {
            List<String> woods = new ArrayList<>(Woods.VANILLA);
            for (String w : Woods.BIOMES) if (Woods.exists(w)) woods.add(w);
            for (int k = 0; k < woods.size(); k++) {
                String w = woods.get(k);
                addRenderableWidget(new Swatch(X + k % 8 * 26, Y + 121 + k / 8 * 25, w));
            }
        }
        if (plan.levels().size() > 1) for (int k = 0; k < Math.min(5, plan.levels().size()); k++) {
            int to = plan.levels().get(k);
            addRenderableWidget(new Level(X + 80 + k * 26, Y + 204, to));
        }
        back(building.many() ? Page.PIECES : Page.BUILDINGS);
    }

    private void tools() {
        addRenderableWidget(new Small(285, BAR, 22, 22, "rl", say("turn_left", "Turn left"), false, () -> turn(Rotation.COUNTERCLOCKWISE_90)));
        addRenderableWidget(new Small(310, BAR, 22, 22, "rr", say("turn_right", "Turn right"), false, () -> turn(Rotation.CLOCKWISE_90)));
        boolean mirrored = preview().getRotationMirror().mirror() != net.minecraft.world.level.block.Mirror.NONE;
        addRenderableWidget(new Small(335, BAR, 22, 22, "mi", say("mirror", "Mirror"), mirrored, () -> {
            preview().mirror();
            rebuildWidgets();
        }));
        addRenderableWidget(new Small(360, BAR, 22, 22, "up", say("up", "Move up. The arrow keys move it sideways."), false, () -> preview().move(new BlockPos(0, 1, 0))));
        addRenderableWidget(new Small(385, BAR, 22, 22, "dn", say("down", "Move down. The arrow keys move it sideways."), false, () -> preview().move(new BlockPos(0, -1, 0))));
        if (CityView.there()) {
            Small view = new Small(414, BAR, 68, 22, "rts", say("city", "City view"), CityView.on(), () ->
                    CityView.toggle(this, (x, y) -> covers(fit.toX(x), fit.toY(y)), Math.round((PANEL + 5) * fit.scale() + fit.x())));
            Component problem = CityView.problem();
            if (problem != null) {
                view.active = false;
                view.tip = problem;
            }
            addRenderableWidget(view);
        }
        addRenderableWidget(new Plain(490, 50, say("cancel", "Cancel"), true, this::cancel));
        Component stop = building == null ? null : missing(building);
        Plain go = new Plain(546, 76, say("build", "Build here"), false, this::build_);
        go.active = plan != null && loading == null && preview().getBlueprint() != null && stop == null;
        addRenderableWidget(go.tip(stop));
    }

    private void turn(Rotation by) {
        preview().rotate(by);
    }

    private boolean covers(double x, double y) {
        return x >= 5 && x < PANEL && y >= 12 + DUCK * down && y < Math.max(348, 360 * down) || x >= 270 && x < 636 && y >= 300 && y < 348;
    }

    @Override
    protected void behind(GuiGraphics g) {}

    @Override
    protected void below(GuiGraphics g, int mouseX, int mouseY) {
        duck(mouseX, mouseY);
        float in = coming(0), up = coming(90), low = DUCK * Motion.settle(down);
        if (down == 0) low = 0;
        for (var child : children()) if (child instanceof Wood wood) { // the buttons come in with what they are on
            if (wood.getX() < PANEL) {
                wood.shiftX = -275 * in;
                wood.shiftY = low;
                wood.visible = down < 1;
            }
            else wood.shiftY = 64 * up;
        }
        g.pose().pushPose();
        g.pose().translate(0, Art.snap(64 * up), 0);
        Art.panel(g, Book.LEATHER, 270, 300, 366, 48);
        g.pose().popPose();
        g.pose().pushPose();
        g.pose().translate(Art.snap(-275 * in), Art.snap(low), 0);
        paper(g);
        g.pose().popPose();
    }

    /** Slides the book down while the player looks at the place, and up again when the mouse comes back to it. */
    private void duck(int mouseX, int mouseY) {
        long now = Motion.now();
        boolean keys = minecraft.getLastInputType() == net.minecraft.client.InputType.KEYBOARD_TAB && getFocused() instanceof Wood wood && wood.getX() < PANEL;
        boolean wanted = page != Page.DESIGN || keys || loading == null && preview().getBlueprint() == null
                || mouseX < PANEL && (down > .5f ? mouseY >= 12 + DUCK : mouseY >= 0);
        if (wanted) away = 0;
        else if (away == 0) away = now;
        // a moment to look around first, longer when the window has only just opened
        boolean go = away != 0 && now - away > 350 && now - born > 1600;
        float step = Motion.still() ? 1 : Math.min(60, now - moved) / 380f;
        moved = now;
        down = Math.max(0, Math.min(1, down + (go ? step : wanted ? -step : 0)));
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        return down > .3f && fit.toX(x) < PANEL ? covers(fit.toX(x), fit.toY(y)) : super.mouseClicked(x, y, button);
    }

    /** How far away something still is while the window opens: from 1 to 0, once a little past its place and back. */
    private float coming(int late) {
        float t = (Motion.now() - born - late) / 420f;
        if (Motion.still() || t >= 1) return 0;
        if (t <= 0) return 1;
        float back = t - 1, spring = 1.35f;
        return -(back * back * ((spring + 1) * back + spring));
    }

    private void paper(GuiGraphics g) {
        Art.panel(g, Book.LEATHER, 5, 12, 260, 336);
        Art.panel(g, Art.PAPER, 17, 24, 236, 312);
        Book.divider(g, X, Y + 20, WIDE);
        Catalogue.Category shown = Catalogue.get().categories().get(category);
        String title = switch (page) {
            case CATEGORIES -> getTitle().getString();
            case BUILDINGS -> name(shown.name());
            case PIECES -> name(building.name());
            case DESIGN -> building.many() ? plan.name() : name(building.name());
            case PLACE -> say("how", "How to place it").getString();
        };
        Book.title(g, title, X, Y, page == Page.CATEGORIES ? WIDE : 172);
        if (page == Page.BUILDINGS) Art.text(g, name(shown.note()), X, Y + 33, Book.RED, 0);
        if (page == Page.PIECES || page == Page.DESIGN) {
            Art.text(g, say("style", "Style").getString(), X, Y + 34, Book.RED, 0);
            value(g, 45, name(Catalogue.get().styles().get(plan.style())), "");
            Art.text(g, say("variant", "Variant").getString(), X, Y + 71, Book.RED, 0);
            int count = variants().size();
            value(g, 82, (variant() + 1) + ". " + (building.many() ? plan.of() : plan.name().replace(", design ", " ")), count > 1 ? say("of", "of %s", count).getString() : "");
        }
        if (page == Page.PIECES && pieces().size() > ROWS) {
            int all = pieces().size(), tall = ROWS * 15, bar = Math.max(12, tall * ROWS / all);
            g.fill(X + WIDE - 5, Y + 110, X + WIDE - 1, Y + 110 + tall, 0xFFCFA186);
            int at = Y + 110 + (tall - bar) * scroll / (all - ROWS);
            g.fill(X + WIDE - 5, at, X + WIDE - 1, at + bar, 0xFF845937);
        }
        if (page != Page.DESIGN) return;
        Art.text(g, say("wood", "Starting wood").getString(), X, Y + 109, Book.RED, 0);
        if (plan.wood().isEmpty()) Art.text(g, say("no_wood", "This one has no wood in it.").getString(), X, Y + 122, Book.SOFT, 0);
        else {
            String own = wood.equals(plan.wood()) ? " " + say("own", "(its own)").getString() : "";
            Art.text(g, name(Woods.title(wood)) + own, X + 76, Y + 109, Book.SOFT, 0);
        }
        if (plan.levels().size() > 1) {
            Art.text(g, say("look", "Look at level").getString(), X, Y + 209, Book.RED, 0);
            StringBuilder later = new StringBuilder();
            for (List<Object> change : plan.later()) later.append(later.isEmpty() ? "" : ", ")
                    .append(say("from", "%s from level %s", name(Woods.title(String.valueOf(change.get(1)))).toLowerCase(Locale.ROOT), ((Number) change.get(0)).intValue()).getString());
            if (!plan.wood().isEmpty()) Book.words(g, font.split(plan.later().isEmpty() ? say("keeps", "Keeps its starting wood at every level.") : say("mostly", "Mostly %s.", later.toString()), 200), X, Y + 232, Book.SOFT);
        }
    }

    private void value(GuiGraphics g, int y, String text, String note) {
        g.fill(X + 18, Y + y, X + 190, Y + y + 18, 0xFF936946);
        g.fill(X + 19, Y + y + 1, X + 189, Y + y + 17, 0xFFFFF0D8);
        int extra = note.isEmpty() ? 0 : font.width(note) + 6;
        text = Art.shorten(text, 164 - extra);
        int at = X + 104 - (font.width(text) + extra) / 2;
        Art.text(g, text, at, Y + y + 5, Book.INK, 0);
        if (extra > 0) Art.text(g, note, at + font.width(text) + 6, Y + y + 5, Book.SOFT, 0);
    }

    // ---------------- keys and wheel ----------------

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        InputConstants.Key pressed = InputConstants.Type.KEYSYM.getOrCreate(key);
        if (ModKeyMappings.PLACE.get().isActiveAndMatches(pressed)) {
            build_();
            return true;
        }
        for (var lazy : List.of(ModKeyMappings.MOVE_FORWARD, ModKeyMappings.MOVE_BACK, ModKeyMappings.MOVE_LEFT, ModKeyMappings.MOVE_RIGHT,
                ModKeyMappings.MOVE_UP, ModKeyMappings.MOVE_DOWN, ModKeyMappings.ROTATE_CW, ModKeyMappings.ROTATE_CCW, ModKeyMappings.MIRROR)) {
            if (!lazy.get().isActiveAndMatches(pressed)) continue;
            tool.onUnhandledKeyTyped(0, key); // it moves things the way it always did
            rebuildWidgets();
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double amount) {
        if (page == Page.PIECES && fit.toX(x) < PANEL) {
            scroll -= (int) Math.signum(amount) * 2;
            rebuildWidgets();
            return true;
        }
        return super.mouseScrolled(x, y, amount);
    }

    // ---------------- what it is made of ----------------

    private static void icon(GuiGraphics g, String id, int x, int y, float size) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(size / 16, size / 16, 1);
        g.renderFakeItem(new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation(id))), 0, 0);
        g.pose().popPose();
    }

    /** A category or a building: a picture and its name. */
    private static final class Tile extends Wood {
        private final String icon;
        private final boolean on, dim;

        Tile(int x, int y, int w, int h, String name, String icon, boolean on, @Nullable Component missing, Runnable action) {
            super(x, y, w, h, Component.literal(name), action);
            this.icon = icon;
            this.on = on;
            this.dim = missing != null;
            tip = missing;
        }

        @Override
        protected boolean lifts() {
            return false;
        }

        @Override
        protected void draw(GuiGraphics g, int mouseX, int mouseY) {
            boolean bright = on || lit();
            g.fill(0, 0, width, height, bright ? 0xFFFFF0D8 : 0xFFE8C5A4);
            Book.frame(g, 0, 0, width, height, bright ? Book.RED : 0xFFC79A78);
            boolean big = height > 30;
            icon(g, icon, big ? 39 : 4, big ? 2 : 3, big ? 24 : 21);
            var font = Minecraft.getInstance().font;
            var lines = font.split(getMessage(), big ? 98 : 70);
            int top = big ? 26 + (20 - lines.size() * 10) / 2 + 1 : (height - lines.size() * 10) / 2 + 1;
            for (int k = 0; k < lines.size(); k++)
                Art.text(g, lines.get(k), big ? (width - font.width(lines.get(k))) / 2f : 30, top + k * 10, dim ? 0xFF936946 : Book.INK, 0);
            if (dim) {
                g.pose().pushPose();
                g.pose().translate(0, 0, 200);
                g.fill(1, 1, 28, height - 1, 0x99E8C5A4);
                g.pose().popPose();
            }
        }
    }

    private static final class Link extends Wood {
        Link(int x, int y, Component text, Runnable action) {
            super(x, y, Minecraft.getInstance().font.width(text) + 6, 13, text, action);
            setX(X + WIDE - width);
        }

        @Override
        protected boolean lifts() {
            return false;
        }

        @Override
        protected void draw(GuiGraphics g, int mouseX, int mouseY) {
            Art.text(g, getMessage().getString(), 3, 2, lit() ? Book.RED : Book.SOFT, 0);
        }
    }

    /** One of the woods, shown by its planks. */
    private final class Swatch extends Wood {
        private final String wood;

        Swatch(int x, int y, String wood) {
            super(x, y, 22, 22, Component.literal(name(Woods.title(wood))), () -> paint(wood));
            this.wood = wood;
            tip = wood.equals(plan.wood()) ? say("designed", "%s, the wood it was designed in", getMessage()) : getMessage();
        }

        @Override
        protected boolean lifts() {
            return false;
        }

        @Override
        protected void draw(GuiGraphics g, int mouseX, int mouseY) {
            boolean on = wood.equals(BuildMenu.wood);
            g.fill(0, 0, 22, 22, on ? Book.RED : Art.INK);
            if (on) Book.frame(g, 2, 2, 18, 18, 0xFFE0AC48);
            else g.fill(1, 1, 21, 21, lit() ? 0xFFFFF0D8 : 0xFFE8C5A4);
            ResourceLocation planks = Woods.planks(wood);
            TextureAtlasSprite sprite = Minecraft.getInstance().getTextureAtlas(net.minecraft.world.inventory.InventoryMenu.BLOCK_ATLAS)
                    .apply(new ResourceLocation(planks.getNamespace(), "block/" + planks.getPath()));
            g.blit(3, 3, 0, 16, 16, sprite);
        }
    }

    /** The two at the end of the bar, made like the leather ones beside them. */
    private static final class Plain extends Wood {
        private final boolean red;

        Plain(int x, int w, Component text, boolean red, Runnable action) {
            super(x, BAR, w, 22, text, action);
            this.red = red;
        }

        @Override
        protected boolean lifts() {
            return false;
        }

        @Override
        protected void draw(GuiGraphics g, int mouseX, int mouseY) {
            g.fill(0, 0, width, height, Art.DARK);
            g.fill(1, 1, width - 1, height - 1, !active ? 0xFF5A4636 : red ? lit() ? 0xFFB22520 : 0xFF93171D : lit() ? 0xFF5E8264 : 0xFF4C6C52);
            g.fill(1, 1, width - 1, 3, !active ? 0xFF6D5544 : red ? 0xFFCC443B : 0xFF7F9D72);
            g.fill(1, height - 3, width - 1, height - 1, !active ? 0xFF45342A : red ? 0xFF7D0D19 : 0xFF34503C);
            Art.centered(g, Art.shorten(getMessage().getString(), width - 6), width / 2f + .5f, 7, !active ? 0xFF9A8270 : lit() ? 0xFFFFFFA0 : 0xFFFFFFFF, active ? Art.SHADOW : 0);
        }
    }

    private final class Level extends Wood {
        private final int number;

        Level(int x, int y, int number) {
            super(x, y, 20, 18, say("level", "Level %s", number), () -> {
                level = number;
                load();
                rebuildWidgets();
            });
            this.number = number;
        }

        @Override
        protected boolean lifts() {
            return false;
        }

        @Override
        protected void draw(GuiGraphics g, int mouseX, int mouseY) {
            boolean on = level == number;
            g.fill(0, 0, 20, 18, on ? 0xFF93171D : lit() ? 0xFFFFF0D8 : 0xFFE8C5A4);
            Book.frame(g, 0, 0, 20, 18, on ? Art.DARK : 0xFFC79A78);
            if (on) g.fill(1, 1, 19, 2, 0xFFCC443B);
            Art.centered(g, String.valueOf(number), 10.5f, 5, on ? Art.PALE_GOLD : Book.INK, 0);
        }
    }

    /** A leather button with a picture drawn dot by dot. */
    private static final class Small extends Wood {
        private static final java.util.Map<String, String> DOTS = java.util.Map.of(
                "left", "....#.../...##.../..###.../.####.../..###.../...##.../....#...", "right", ".#....../.##...../.###..../.####.../.###..../.##...../.#......",
                "rl", "..#........./.##........./#######...../.##....##.../..#......#../.........##./..........#./..........#./.........##./#.......##../.##...##..../...###......",
                "rr", ".........#../.........##./.....#######/...##....##./..#......#../.##........./.#........../.#........../.##........./..##.......#/....##...##./......###...",
                "mi", ".....##...../..#..##..#../.##..##..##./###..##..###/####.##.####/###..##..###/.##..##..##./..#..##..#../.....##...../.....##...../.....##...../............",
                "up", "............/.....##...../....####..../...######.../..########../.....##...../.....##...../.....##...../.....##...../............/..########../............",
                "dn", "............/.....##...../.....##...../.....##...../.....##...../..########../...######.../....####..../.....##...../............/..########../............",
                "rts", "............/############/#..........#/#.##....##.#/#.#......#.#/#....##....#/#....##....#/#.#......#.#/#.##....##.#/#..........#/############/............");
        private final String picture;
        private final boolean on;

        Small(int x, int y, int w, int h, String picture, Component name, boolean on, Runnable action) {
            super(x, y, w, h, name, action);
            this.picture = picture;
            this.on = on;
            tip = picture.equals("rts") ? say("city_tip", "See the site from above. Click the ground to put the building there.") : name;
        }

        @Override
        protected boolean lifts() {
            return false;
        }

        @Override
        protected void draw(GuiGraphics g, int mouseX, int mouseY) {
            boolean arrow = width == 16;
            g.fill(0, 0, width, height, Art.DARK);
            g.fill(1, 1, width - 1, height - 1, on ? 0xFF93171D : arrow ? lit() ? 0xFF9B7244 : 0xFF845937 : lit() ? 0xFF7A4F33 : 0xFF683F23);
            g.fill(1, 1, width - 1, 2, on ? 0xFFCC443B : arrow ? 0xFFAD8854 : 0xFF7A4F33);
            g.fill(1, height - 2, width - 1, height - 1, on ? 0xFF7D0D19 : arrow ? 0xFF6D4327 : 0xFF45230F);
            int left = arrow ? 4 : 5, color = !active ? 0xFF7A5A40 : arrow ? 0xFFFFFFFF : 0xFFFFE1B8;
            String[] rows = DOTS.get(picture).split("/");
            for (int y = 0; y < rows.length; y++) for (int x = 0; x < rows[y].length(); x++) if (rows[y].charAt(x) == '#') g.fill(left + x, left + y, left + x + 1, left + y + 1, color);
            if (width > 30) Art.text(g, Art.shorten(getMessage().getString(), width - 22), 20, 7, active ? Art.PALE_GOLD : 0xFF7A5A40, 0);
        }
    }
}
