package studio.boloto.vatracolonies.guide;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.logging.LogUtils;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.gui.IRecipeLayoutDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotView;
import mezz.jei.api.recipe.IFocus;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import studio.boloto.vatracolonies.Network;
import studio.boloto.vatracolonies.menus.Art;
import studio.boloto.vatracolonies.menus.Fit;
import studio.boloto.vatracolonies.menus.MenuScreen;
import studio.boloto.vatracolonies.menus.Motion;
import studio.boloto.vatracolonies.skills.Skills;

/**
 * The pages of the crafting guide, drawn for 640 by 360 units like our menus: an open book, or beside a crafting grid only its left page, with
 * the right one laid over the grid while something is picked.
 */
final class GuideBook {
    private static final Logger LOG = LogUtils.getLogger();
    private static final ResourceLocation LEATHER = Art.of("panel_leather"), BIG_SLOT = Art.of("slot_result"), ARROW = Art.of("arrow"),
            BUTTON = Art.of("button"), BUTTON_HOVER = Art.of("button_hover"), BUTTON_OFF = Art.of("button_off");
    private static final int INK = Art.INK, SOFT = 0xFF7A4F33, FAINT = 0x597A4F33, RED = 0xFF93171D, WAX = 0xFF7D0D19;
    private static final int COLUMNS = 8, ROWS = 8, STEP = 24, WIDE = 188, TOP = 42;

    /** A place that can be pressed. Collected anew each frame. */
    private record Spot(float x, float y, float w, float h, Runnable act) {
        boolean has(double mx, double my) {
            return mx >= x && my >= y && mx < x + w && my < y + h;
        }
    }

    /** One way to make something, on any mod's page. */
    private record Way(IRecipeCategory<?> category, Object recipe) {
        @Nullable
        CraftingRecipe craft() {
            return recipe instanceof CraftingRecipe craft && category.getRecipeType().equals(RecipeTypes.CRAFTING) && craft.getIngredients().stream().anyMatch(i -> !i.isEmpty()) ? craft : null;
        }
    }

    private record Before(GuideIndex.Thing thing, int way) {}

    // where the player was, for the next time
    private static Group group = Group.WEAPONS;
    private static boolean onlyCan;
    private static int page;

    /** The open grid's size, or 3 by 3 for the whole book. */
    private final boolean beside;
    private final int gridWidth, gridHeight;
    private final List<Spot> spots = new ArrayList<>();
    private final EditBox search, amount;
    @Nullable
    private EditBox typing;

    private GuideIndex index;
    private List<GuideIndex.Entry> list = List.of();
    private boolean stale = true;
    private List<ItemStack> stock = List.of();

    @Nullable
    private GuideIndex.Thing thing;
    private final Deque<Before> back = new ArrayDeque<>();
    private List<Way> ways = List.of();
    private int way, times = 1, most;
    private boolean usedFor;
    private int usedPage;
    @Nullable
    private Uses uses;
    @Nullable
    private IRecipeLayoutDrawable<?> layout;
    private GridFill.Plan plan;
    private final Set<IRecipeSlotView> without = new HashSet<>();
    private String missing = "";
    private long turned;

    private int mx, my;
    @Nullable
    private Component tip;
    private ItemStack tipStack = ItemStack.EMPTY;
    private Runnable later;

    /** @param grid width and height of the crafting grid this is beside, or null for the whole book */
    GuideBook(@Nullable int[] grid) {
        beside = grid != null;
        gridWidth = beside ? grid[0] : 3;
        gridHeight = beside ? grid[1] : 3;
        search = box(Component.translatable("vatracolonies.guide.search"), 50);
        search.setResponder(text -> {
            page = 0;
            stale = true;
        });
        amount = box(Component.translatable("vatracolonies.guide.times"), 2);
        amount.setFilter(text -> text.chars().allMatch(c -> c >= '0' && c <= '9'));
        amount.setResponder(text -> {
            if (text.isEmpty()) return;
            int wanted = Integer.parseInt(text), can = Math.max(1, Math.min(Math.max(1, most), wanted));
            times = can;
            if (can != wanted) amount.setValue(Integer.toString(can));
        });
        if (Minecraft.getInstance().getConnection() != null) Network.sendToServer(new Network.AskLocks());
    }

    private static EditBox box(Component name, int length) {
        EditBox box = new EditBox(Minecraft.getInstance().font, 0, 0, 100, 10, name);
        box.setBordered(false);
        box.setMaxLength(length);
        box.setTextColor(0x45230F);
        return box;
    }

    static Component text(String key, Object... with) {
        return Component.translatable("vatracolonies.guide." + key, with);
    }

    private static String say(String key, Object... with) {
        return text(key, with).getString();
    }

    // ---- what is shown

    /** @param stock everything the player could put into the grid */
    void draw(GuiGraphics g, Fit fit, int mouseX, int mouseY, List<ItemStack> stock) {
        mx = mouseX;
        my = mouseY;
        spots.clear();
        tip = null;
        tipStack = ItemStack.EMPTY;
        this.stock = stock;
        GuideIndex now = GuideIndex.current();
        if (now != index) {
            index = now;
            stale = true;
            back.clear();
            if (thing != null && now != null) open(now.find(thing.stack), 0);
        }
        if (index != null) {
            index.work(8_000_000);
            if (index.check(stock, gridWidth, gridHeight)) {
                stale = true;
                supplies();
            }
        }
        if (beside) {
            bookmarks(g, 58, 38);
            Art.panel(g, Art.PAPER, 82, 28, 218, 304);
            left(g, 96);
            if (thing != null) {
                Art.panel(g, Art.PAPER, 306, 28, 218, 304);
                right(g, 321);
                link(g, text("close"), 321 + WIDE - width(text("close")) - 4, 312, false, true, this::close);
            }
        } else {
            bookmarks(g, 74, 42);
            Art.panel(g, LEATHER, 96, 22, 448, 316);
            Art.panel(g, Art.PAPER, 103, 28, 218, 304);
            Art.panel(g, Art.PAPER, 319, 28, 218, 304);
            left(g, 117);
            if (index != null && index.ready() && thing == null) {
                List<GuideIndex.Entry> first = entries();
                if (!first.isEmpty()) open(first.get(0).shown(), 0);
            }
            if (thing != null) right(g, 334);
        }
        if (later != null) {
            Runnable act = later;
            later = null;
            act.run();
        }
    }

    /** What to say next to the mouse, on top of everything. */
    void tip(GuiGraphics g, Fit fit) {
        if (tip != null) MenuScreen.tip(g, fit, tip, mx, my);
    }

    /** The thing whose own tooltip belongs next to the mouse. */
    ItemStack tipStack() {
        return tipStack;
    }

    private boolean over(float x, float y, float w, float h) {
        return mx >= x && my >= y && mx < x + w && my < y + h;
    }

    private static Font font() {
        return Minecraft.getInstance().font;
    }

    private static int width(Component text) {
        return font().width(text);
    }

    private void bookmarks(GuiGraphics g, int x0, int y0) {
        for (Group each : Group.values()) {
            int y = y0 + each.ordinal() * 28;
            boolean on = each == group && search.getValue().isBlank(), lit = over(x0 - (on ? 5 : 0), y, 24, 24);
            int x = x0 - (on ? 5 : lit ? 2 : 0), w = x0 + 26 - x + 4;
            g.fill(x, y, x + w, y + 24, Art.DARK);
            g.fill(x + 1, y + 1, x + w, y + 23, on ? RED : 0xFF683F23);
            g.fill(x + 1, y + 1, x + w, y + 2, on ? 0xFFCC443B : 0xFF7A4F33);
            g.fill(x + 1, y + 22, x + w, y + 23, on ? WAX : INK);
            g.renderItem(each.icon(), x + 4, y + 4);
            if (lit) tip = each.title();
            spots.add(new Spot(x, y, x0 + 24 - x, 24, () -> {
                group = each;
                page = 0;
                search.setValue("");
                stale = true;
                focus(null);
            }));
        }
        if (thing != null) stations(g, beside ? 522 : 542, beside ? 38 : 42);
        // the pages lie on top of the bookmarks and their items
        g.flush();
        g.pose().translate(0, 0, 160);
    }

    /** The first way of each kind (crafting table, stonecutter, a citizen's hut...), in order. */
    private List<Integer> kinds() {
        List<Integer> first = new ArrayList<>();
        for (int k = 0; k < ways.size(); k++) if (k == 0 || ways.get(k).category != ways.get(k - 1).category) first.add(k);
        return first;
    }

    /** One more bookmark at the right edge for each place the thing can be made at, as JEI has them at its left. */
    private void stations(GuiGraphics g, int x0, int y0) {
        List<Integer> first = kinds();
        int now = 0, fit = 10;
        while (now + 1 < first.size() && first.get(now + 1) <= way) now++;
        int from = Math.max(0, Math.min(first.size() - fit, now - fit / 2));
        for (int k = from; k < Math.min(first.size(), from + fit); k++) {
            int start = first.get(k), count = (k + 1 < first.size() ? first.get(k + 1) : ways.size()) - start, y = y0 + (k - from) * 28;
            boolean on = k == now && !usedFor, lit = over(x0, y, 24 + (on ? 5 : 0), 24);
            int w = 26 + (on ? 5 : lit ? 2 : 0);
            g.fill(x0 - 4, y, x0 + w, y + 24, Art.DARK);
            g.fill(x0 - 4, y + 1, x0 + w - 1, y + 23, on ? RED : 0xFF683F23);
            g.fill(x0 - 4, y + 1, x0 + w - 1, y + 2, on ? 0xFFCC443B : 0xFF7A4F33);
            g.fill(x0 - 4, y + 22, x0 + w - 1, y + 23, on ? WAX : INK);
            Way each = ways.get(start);
            ItemStack station = station(each);
            int ix = x0 + w - 22;
            if (!station.isEmpty()) g.renderItem(station, ix, y + 4);
            else if (each.category.getIcon() != null) each.category.getIcon().draw(g, ix + (16 - each.category.getIcon().getWidth()) / 2, y + 4 + (16 - each.category.getIcon().getHeight()) / 2);
            if (lit) tip(station.isEmpty() ? each.category.getTitle().getString() : station.getHoverName().getString(), count > 1 ? say("ways", count) : "");
            spots.add(new Spot(x0, y, w, 24, () -> {
                usedFor = false;
                turn(start);
            }));
        }
        // more above or below
        if (from > 0) g.fill(x0 + 8, y0 - 4, x0 + 16, y0 - 2, RED);
        if (from + fit < first.size()) g.fill(x0 + 8, y0 + fit * 28 - 2, x0 + 16, y0 + fit * 28, RED);
    }

    private List<GuideIndex.Entry> entries() {
        if (!stale || index == null || !index.ready()) return list;
        stale = false;
        String words = search.getValue().trim().toLowerCase(Locale.ROOT);
        List<GuideIndex.Entry> can = new ArrayList<>(), rest = new ArrayList<>();
        for (GuideIndex.Entry entry : index.entries()) {
            if (words.isEmpty() ? entry.group != group : entry.things.stream().noneMatch(each -> each.lower.contains(words))) continue;
            if (entry.can) can.add(entry);
            else if (!onlyCan) rest.add(entry);
        }
        can.addAll(rest);
        return list = can;
    }

    private void left(GuiGraphics g, int x) {
        boolean searching = !search.getValue().isBlank();
        big(g, searching ? say("found") : group.title().getString(), x, TOP, 188);
        field(g, search, x, TOP + 21, 190, 15);
        if (search.getValue().isEmpty() && typing != search) Art.text(g, say("search"), x + 5, TOP + 25, 0xFF936946, 0);
        int next = x + 1 + link(g, text("everything"), x + 1, TOP + 41, !onlyCan, true, () -> only(false)) + 5;
        link(g, text("can_make"), next, TOP + 41, onlyCan, true, () -> only(true));

        if (index == null || !index.ready()) {
            Art.text(g, say(index == null ? "waiting" : "writing"), x, 132, SOFT, 0);
            if (index != null) {
                g.fill(x, 146, x + 190, 150, 0xFFC79A78);
                g.fill(x, 146, x + Math.round(190 * index.progress()), 150, RED);
            }
            return;
        }
        List<GuideIndex.Entry> shown = entries();
        String words = search.getValue().trim().toLowerCase(Locale.ROOT);
        int full = COLUMNS * ROWS, pages = Math.max(1, (shown.size() + full - 1) / full);
        page = Math.max(0, Math.min(page, pages - 1));
        for (int k = 0; k < full && page * full + k < shown.size(); k++) {
            GuideIndex.Entry entry = shown.get(page * full + k);
            GuideIndex.Thing show = entry.shown(words);
            int cx = x + k % COLUMNS * STEP, cy = 102 + k / COLUMNS * STEP;
            if (cell(g, show.stack, cx, cy, entry.can, thing != null && thing.entry == entry)) {
                List<String> notes = new ArrayList<>();
                if (entry.things.size() > 1) notes.add(say("kinds", entry.things.size()));
                if (entry.can) notes.add(say("can_now"));
                else if (!show.made) notes.add(say("found_only"));
                tip(entry.things.size() > 1 ? entry.name : show.name, String.join(", ", notes));
            }
            if (entry.things.size() > 1) for (int d = 0; d < 3; d++) above(g, cx + 12 + d * 3, cy + 18, 2, 2, INK);
            spots.add(new Spot(cx, cy, 22, 22, () -> {
                back.clear();
                open(show, 0);
            }));
        }
        if (shown.isEmpty()) {
            int y = 132;
            for (FormattedCharSequence line : font().split(text(searching ? "nothing.search" : onlyCan ? "nothing.can" : "nothing"), 186)) {
                Art.text(g, line, x, y, SOFT, 0);
                y += 10;
            }
        }
        int bottom = 102 + ROWS * STEP + 4;
        link(g, text("back"), x, bottom - 1, false, page > 0, () -> page--);
        Art.centered(g, say("page", page + 1, pages), x + 95, bottom + 1, SOFT, 0);
        link(g, text("next"), x + 190 - width(text("next")) - 6, bottom - 1, false, page < pages - 1, () -> page++);
    }

    private void only(boolean can) {
        onlyCan = can;
        page = 0;
        stale = true;
    }

    private void right(GuiGraphics g, int x) {
        g.pose().pushPose();
        if (!Motion.still()) g.pose().translate(Art.snap(4 * (1 - Motion.part(turned, 0, 160))), 0, 0);
        Art.picture(g, BIG_SLOT, x, TOP, 26, 26);
        g.renderItem(thing.stack, x + 5, TOP + 5);
        if (over(x, TOP, 26, 26)) tipStack = thing.stack;
        boolean came = !back.isEmpty();
        big(g, thing.name, x + 33, TOP - 1, WIDE - 33);
        Art.text(g, (thing.made || !ways.isEmpty() ? thing.group.title() : text("found_in_world")).getString(), x + 33, TOP + 17, SOFT, 0);
        if (came) link(g, text("back"), x + WIDE - width(text("back")) - 6, TOP + 15, false, true, () -> {
            Before last = back.pop();
            show(last.thing, last.way);
        });

        int y = TOP + 34;
        if (thing.entry != null && thing.entry.things.size() > 1) variants(g, x, y);
        y += 26;
        List<Map.Entry<GuideIndex.Thing, Way>> used = uses == null ? List.of() : uses.list();
        int next = x + 2 + link(g, text("how"), x + 2, y, !usedFor, true, () -> usedFor = false) + 6;
        link(g, used.isEmpty() ? text("used") : text("used.count", used.size()), next, y, usedFor, !used.isEmpty(), () -> usedFor = true);
        y += 19;
        if (usedFor && !used.isEmpty()) used(g, x, y, used);
        else if (ways.isEmpty()) {
            for (FormattedCharSequence line : font().split(text("not_made"), WIDE - 8)) {
                Art.text(g, line, x + 2, y + 22, SOFT, 0);
                y += 10;
            }
            strip(g, x, y + 40, used);
        } else recipe(g, x, y, used);
        g.pose().popPose();
    }

    private void variants(GuiGraphics g, int x, int y) {
        List<GuideIndex.Thing> all = thing.entry.things;
        int fit = 9, from = Math.max(0, Math.min(all.size() - fit, all.indexOf(thing) - fit / 2));
        for (int k = 0; k < fit && from + k < all.size(); k++) {
            GuideIndex.Thing each = all.get(from + k);
            int cx = x + k * 20;
            g.pose().pushPose();
            g.pose().translate(cx - 1, y - 1, 0);
            boolean lit = over(cx, y, 19, 19), on = each == thing;
            box(g, 0, 0, 20, each.can, on, lit);
            g.renderItem(each.stack, 2, 2);
            g.pose().popPose();
            if (lit) tip(each.name, each.can ? say("can_now") : "");
            spots.add(new Spot(cx, y, 19, 19, () -> show(each, 0)));
        }
        // more at either side
        if (from > 0) above(g, x - 5, y + 7, 2, 5, RED);
        if (from + fit < all.size()) above(g, x + fit * 20 + 2, y + 7, 2, 5, RED);
    }

    private void used(GuiGraphics g, int x, int y, List<Map.Entry<GuideIndex.Thing, Way>> used) {
        int columns = 7, full = columns * 7, pages = (used.size() + full - 1) / full;
        usedPage = Math.min(usedPage, pages - 1);
        for (int k = 0; k < full && usedPage * full + k < used.size(); k++) use(g, used.get(usedPage * full + k), x + k % columns * STEP, y + k / columns * STEP);
        if (pages > 1) {
            Component more = text("more", usedPage + 1, pages);
            link(g, more, x + WIDE - width(more) - 6, y + 171, false, true, () -> usedPage = (usedPage + 1) % pages);
        }
    }

    private void use(GuiGraphics g, Map.Entry<GuideIndex.Thing, Way> use, int x, int y) {
        GuideIndex.Thing made = use.getKey();
        if (cell(g, made.stack, x, y, made.can, false)) tip(made.name, made.can ? say("can_now") : "");
        spots.add(new Spot(x, y, 22, 22, () -> {
            go(made);
            int at = -1;
            for (int k = 0; k < ways.size() && at < 0; k++) if (ways.get(k).recipe == use.getValue().recipe) at = k;
            if (at > 0) turn(at);
        }));
    }

    private void strip(GuiGraphics g, int x, int y, List<Map.Entry<GuideIndex.Thing, Way>> used) {
        if (used.isEmpty()) return;
        Art.text(g, say("used"), x + 2, y, INK, 0);
        for (int k = 0; k < Math.min(7, used.size()); k++) use(g, used.get(k), x + k * STEP, y + 13);
        if (used.size() > 7) link(g, Component.literal("+" + (used.size() - 7)), x + 169, y + 18, false, true, () -> usedFor = true);
    }

    private void recipe(GuiGraphics g, int x, int y, List<Map.Entry<GuideIndex.Thing, Way>> used) {
        Way now = ways.get(way);
        CraftingRecipe craft = now.craft();
        boolean fill = beside && craft != null;
        int room = beside ? 178 : 142;
        Rect2i size = craft == null && layout != null ? layout.getRect() : new Rect2i(0, 0, 116, 72);
        int height = fill ? 112 : Math.max(112, Math.min(room, size.getHeight() + 34));
        g.fill(x, y, x + WIDE, y + height, 0xFFC79A78);
        g.fill(x + 1, y + 1, x + WIDE - 1, y + height - 1, 0xFFF0C6A6);

        ItemStack station = station(now);
        String where = station.isEmpty() ? now.category.getTitle().getString() : station.getHoverName().getString();
        if (!station.isEmpty()) g.renderItem(station, x + 5, y + 4);
        if (!station.isEmpty() && over(x + 5, y + 4, 16, 16)) tip(where, now.category.getTitle().getString());
        int from = way, to = way + 1; // the ways at this station; the bookmarks lead to the others
        while (from > 0 && ways.get(from - 1).category == now.category) from--;
        while (to < ways.size() && ways.get(to).category == now.category) to++;
        int start = from, count = to - from;
        Component turn = text("way", way - start + 1, count);
        int side = count > 1 ? width(turn) + 10 : 4;
        Art.text(g, Art.shorten(where, WIDE - 26 - side), x + 26, y + 9, INK, 0);
        if (count > 1) link(g, turn, x + WIDE - side + 2, y + 6, false, true, () -> turn(start + (way - start + 1) % count));

        if (craft != null) grid(g, craft, x, y + 27 + (height - 112) / 2);
        else page(g, x, y + 24, height - 28, size);
        y += height + 5;

        String lock = GuideIndex.locked(thing.stack);
        if (lock != null) {
            g.fill(x + 2, y + 4, x + 10, y + 12, WAX);
            g.fill(x + 3, y + 5, x + 9, y + 11, 0xFFB22520);
            Art.text(g, Art.shorten(say("locked", Component.translatable(Skills.maister(lock))), WIDE - 16), x + 15, y + 5, WAX, 0);
        } else Art.text(g, Art.shorten(missing.isEmpty() ? say("have_all") : say("missing", missing), WIDE - 2), x + 2, y + 5, SOFT, 0);
        if (!fill) {
            if (!beside) strip(g, x, y + 24, used);
            return;
        }
        if (!GridFill.fits(craft, gridWidth, gridHeight)) {
            for (FormattedCharSequence line : font().split(text("needs_table"), WIDE - 4)) Art.text(g, line, x + 2, y += 18, SOFT, 0);
            return;
        }
        boolean can = lock == null && most > 0;
        Art.text(g, say("times"), x + 2, y + 23, can ? INK : FAINT, 0);
        step(g, "\u2212", x + 78, y + 19, 17, can && times > 1, "less", () -> times(times - 1));
        field(g, amount, x + 97, y + 19, 30, 17);
        step(g, "+", x + 129, y + 19, 17, can && times < most, "more_one", () -> times(times + 1));
        step(g, say("max"), x + 150, y + 19, 36, can, "max", () -> times(most));
        if (can) Art.text(g, say("makes", times * craft.getResultItem(GuideIndex.registries()).getCount()), x + 2, y + 41, SOFT, 0);
        boolean lit = can && over(x, y + 54, WIDE, 20);
        Art.slices(g, !can ? BUTTON_OFF : lit ? BUTTON_HOVER : BUTTON, x, y + 54, WIDE, 20, 20, 0, 200, 20);
        Art.centered(g, say("fill"), x + WIDE / 2f, y + 60, !can ? 0xFFB5B0AC : lit ? 0xFFFFFFA0 : 0xFFFFFFFF, 0xFF3A2A20);
        if (can) spots.add(new Spot(x, y + 54, WIDE, 20, () -> {
            Network.sendToServer(new Network.FillGrid(craft.getId(), times));
            close();
        }));
    }

    /** What the player has to press or stand at. */
    private ItemStack station(Way now) {
        return index.runtime.getRecipeManager().createRecipeCatalystLookup(now.category.getRecipeType()).getItemStack().findFirst().orElse(ItemStack.EMPTY);
    }

    /** A crafting table recipe, in our own slots. */
    private void grid(GuiGraphics g, CraftingRecipe craft, int x, int y) {
        int ox = x + (WIDE - 116) / 2, oy = y + 9, width = GridFill.width(craft, 3);
        for (int k = 0; k < 9; k++) Art.picture(g, Art.SLOT, ox + k % 3 * 18, oy + k / 3 * 18, 18, 18);
        List<Ingredient> needs = craft.getIngredients();
        for (int i = 0; i < needs.size(); i++) {
            ItemStack[] any = needs.get(i).getItems();
            int place = i / width * 3 + i % width;
            if (any.length == 0 || place >= 9) continue;
            boolean no = plan != null && plan.missing().contains(i);
            ItemStack show = plan != null && !plan.given().get(i).isEmpty() ? plan.given().get(i).copyWithCount(1) : any[(int) (Motion.now() / 1200 % any.length)];
            int sx = ox + place % 3 * 18, sy = oy + place / 3 * 18;
            if (no) g.fill(sx + 1, sy + 1, sx + 17, sy + 17, 0x8093171D);
            g.renderItem(show, sx + 1, sy + 1);
            if (!over(sx, sy, 18, 18)) continue;
            above(g, sx + 1, sy + 1, 16, 16, 0x55FFFFFF);
            int have = 0;
            for (ItemStack each : stock) if (needs.get(i).test(each)) have += each.getCount();
            tip(show.getHoverName().getString(), (any.length > 1 ? say("any_of", any.length) + ", " : "") + (have == 0 ? say("have_none") : say("have", have)));
            spots.add(new Spot(sx, sy, 18, 18, () -> go(index.find(show))));
        }
        Art.picture(g, ARROW, ox + 60, oy + 19, 24, 17);
        Art.picture(g, BIG_SLOT, ox + 90, oy + 14, 26, 26);
        ItemStack out = craft.getResultItem(GuideIndex.registries());
        g.renderItem(out, ox + 95, oy + 19);
        g.renderItemDecorations(font(), out, ox + 95, oy + 19);
        if (over(ox + 90, oy + 14, 26, 26)) tipStack = out;
    }

    /** A recipe the way its own mod draws it for JEI. */
    private void page(GuiGraphics g, int x, int y, int height, Rect2i size) {
        if (layout == null) return;
        double pixels = Minecraft.getInstance().getWindow().getGuiScale();
        float scale = Math.min(1, Math.min((WIDE - 6f) / size.getWidth(), (float) height / size.getHeight()));
        if (scale < 1 && scale * pixels >= 2) scale = (float) (Math.floor(scale * pixels) / pixels);
        float px = Math.round(x + (WIDE - size.getWidth() * scale) / 2), py = Math.round(y + (height - size.getHeight() * scale) / 2);
        int lx = (int) Math.floor((mx - px) / scale), ly = (int) Math.floor((my - py) / scale);
        IRecipeLayoutDrawable<?> shown = layout;
        shown.setPosition(0, 0);
        g.pose().pushPose();
        g.pose().translate(px, py, 0);
        g.pose().scale(scale, scale, 1);
        shown.drawRecipe(g, lx, ly);
        for (IRecipeSlotView slot : without) slot.drawHighlight(g, 0x6093171D);
        RenderSystem.enableBlend();
        g.pose().popPose();
        if (!over(px, py, size.getWidth() * scale, size.getHeight() * scale)) return;
        shown.getRecipeSlotUnderMouse(lx, ly).ifPresent(slot -> slot.getDisplayedItemStack().ifPresent(stack -> spots.add(new Spot(px, py, size.getWidth(), size.getHeight(), () -> {
            if (!ItemStack.isSameItem(stack, thing.stack)) go(index.find(stack));
        }))));
        g.pose().pushPose();
        g.pose().translate(mx - lx, my - ly, 100);
        shown.drawOverlays(g, lx, ly);
        g.pose().popPose();
    }

    // ---- small parts

    private void tip(String name, String note) {
        tip = note.isEmpty() ? Component.literal(name) : Component.literal(name + "\n").append(Component.literal(note).withStyle(style -> style.withColor(Art.SAND & 0xFFFFFF)));
    }

    /** Draws over the items, which stand out from the page. */
    private static void above(GuiGraphics g, int x, int y, int w, int h, int color) {
        g.pose().pushPose();
        g.pose().translate(0, 0, 200);
        g.fill(x, y, x + w, y + h, color);
        g.pose().popPose();
    }

    private static void box(GuiGraphics g, int x, int y, int size, boolean can, boolean on, boolean lit) {
        int edge = on ? RED : can ? 0xFF4C6C52 : lit ? 0xFF936946 : 0xFFC79A78;
        g.fill(x, y, x + size, y + size, edge);
        int in = on ? 2 : 1;
        g.fill(x + in, y + in, x + size - in, y + size - in, lit || on && !can ? 0xFFFFF0D8 : can ? 0xFFD5D3A0 : 0xFFE8C5A4);
    }

    private boolean cell(GuiGraphics g, ItemStack stack, int x, int y, boolean can, boolean on) {
        boolean lit = over(x, y, 22, 22);
        box(g, x, y, 22, can, on, lit);
        g.renderItem(stack, x + 3, y + 3);
        return lit;
    }

    private void big(GuiGraphics g, String text, int x, int y, int room) {
        if (font().width(text) * 2 > room) {
            Art.text(g, Art.shorten(text, room), x, y + 6, INK, 0);
            return;
        }
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(2, 2, 1);
        Art.text(g, text, 0, 0, INK, 0);
        g.pose().popPose();
    }

    /** Words that can be pressed. @return how much room they take */
    private int link(GuiGraphics g, Component text, int x, int y, boolean on, boolean active, Runnable act) {
        int w = width(text) + 6;
        boolean lit = active && over(x, y, w, 13);
        if (on) {
            g.fill(x - 1, y - 1, x + w + 1, y + 14, Art.DARK);
            g.fill(x, y, x + w, y + 13, WAX);
        }
        Art.text(g, text.getString(), x + 3, y + 3, on ? Art.PALE_GOLD : !active ? FAINT : lit ? RED : SOFT, 0);
        if (active) spots.add(new Spot(x, y, w, 13, act));
        return w;
    }

    private void step(GuiGraphics g, String sign, int x, int y, int w, boolean active, String about, Runnable act) {
        boolean lit = active && over(x, y, w, 17);
        g.fill(x, y, x + w, y + 17, Art.DARK);
        g.fill(x + 1, y + 1, x + w - 1, y + 16, !active ? 0xFF9A8272 : lit ? 0xFF9B7244 : 0xFF845937);
        g.fill(x + 1, y + 1, x + w - 1, y + 2, !active ? 0xFFB09A8A : 0xFFAD8854);
        g.fill(x + 1, y + 15, x + w - 1, y + 16, !active ? 0xFF846C5C : 0xFF6D4327);
        Art.centered(g, sign, x + w / 2f + .5f, y + 5, active ? 0xFFFFFFFF : 0xFFD8CCC4, 0xFF3A2A20);
        if (over(x, y, w, 17)) tip = text(about + ".tip", most);
        if (active) spots.add(new Spot(x, y, w, 17, act));
    }

    private void field(GuiGraphics g, EditBox box, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, typing == box ? RED : 0xFF936946);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFFFFF0D8);
        int text = box == amount ? font().width(box.getValue()) : 0;
        box.setX(box == amount ? x + (w - text) / 2 : x + 5);
        box.setY(y + (h - 7) / 2);
        box.setWidth(w - 9);
        write(g, box, w - 9);
        spots.add(new Spot(x, y, w, h, () -> {
            boolean first = typing != box;
            focus(box);
            if (box == amount && first) {
                box.moveCursorToEnd();
                box.setHighlightPos(0);
            } else box.onClick(mx, my);
        }));
    }

    /** The words in a box. Minecraft's own way adds a shadow, which smears dark letters on light paper. */
    private void write(GuiGraphics g, EditBox box, int room) {
        String all = box.getValue();
        int at = box.getCursorPosition(), from = 0;
        while (from < at && font().width(all.substring(from, at)) > room - 2) from++;
        String seen = font().plainSubstrByWidth(all.substring(from), room);
        int x = box.getX(), y = box.getY(), cursor = x + font().width(all.substring(from, at));
        String marked = box.getHighlighted();
        if (typing == box && !marked.isEmpty()) {
            int first = Math.max(from, all.substring(0, at).endsWith(marked) ? at - marked.length() : at), last = Math.min(from + seen.length(), first + marked.length());
            if (last > first) g.fill(x + font().width(all.substring(from, first)) - 1, y - 1, x + font().width(all.substring(from, last)), y + 9, 0xFFE8B98C);
        }
        Art.text(g, seen, x, y, INK, 0);
        if (typing == box && Motion.now() / 500 % 2 == 0) g.fill(cursor, y - 1, cursor + 1, y + 9, INK);
    }

    private void focus(@Nullable EditBox box) {
        if (typing != null) typing.setFocused(false);
        if (typing == amount && box != amount) amount.setValue(Integer.toString(times));
        typing = box;
        if (box != null) box.setFocused(true);
    }

    // ---- turning pages

    /** Opens a page and remembers this one. */
    private void go(GuideIndex.Thing next) {
        if (next == thing) return;
        if (thing != null) back.push(new Before(thing, way));
        open(next, 0);
    }

    private void open(GuideIndex.Thing next, int at) {
        show(next, at);
    }

    void show(ItemStack stack) {
        if (GuideIndex.current() != null) go(GuideIndex.current().find(stack));
    }

    private void show(GuideIndex.Thing next, int at) {
        focus(null);
        thing = next;
        usedFor = false;
        usedPage = 0;
        turned = Motion.now();
        ways = ways(next.stack, RecipeIngredientRole.OUTPUT);
        uses = new Uses(next);
        turn(Math.min(at, Math.max(0, ways.size() - 1)));
        if (ways.isEmpty()) usedFor = false;
    }

    private void turn(int to) {
        way = to;
        times = 1;
        layout = ways.isEmpty() || ways.get(to).craft() != null ? null : layout(ways.get(to), RecipeIngredientRole.OUTPUT, thing.stack);
        supplies();
        amount.setValue("1");
    }

    void close() {
        focus(null);
        thing = null;
        back.clear();
    }

    private void times(int wanted) {
        times = Math.max(1, Math.min(Math.max(1, most), wanted));
        amount.setValue(Integer.toString(times));
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private List<Way> ways(ItemStack stack, RecipeIngredientRole role) {
        List<Way> found = new ArrayList<>();
        List<IFocus<?>> focus = List.of(index.focus(role, stack));
        var manager = index.runtime.getRecipeManager();
        List<Way> citizens = new ArrayList<>();
        for (IRecipeCategory<?> category : manager.createRecipeCategoryLookup().limitFocus(focus).get().toList()) {
            if (!GuideIndex.making(category)) continue;
            // putting an orb on a weapon isn't a way to make the weapon, but it is what the orb is for
            if (role == RecipeIngredientRole.OUTPUT && category.getRecipeType().getUid().getPath().equals("arcane_anvil")) continue;
            List<Way> here = new ArrayList<>();
            manager.createRecipeLookup((RecipeType) category.getRecipeType()).limitFocus(focus).get().forEach(recipe -> here.add(new Way(category, recipe)));
            if (GuideIndex.byCitizens(category)) citizens.addAll(here);
            else found.addAll(category.getRecipeType().equals(RecipeTypes.CRAFTING) ? 0 : found.size(), here);
        }
        found.addAll(citizens);
        return found;
    }

    @Nullable
    @SuppressWarnings({"unchecked", "rawtypes"})
    private IRecipeLayoutDrawable<?> layout(Way way, RecipeIngredientRole role, ItemStack stack) {
        try {
            var focus = index.runtime.getJeiHelpers().getFocusFactory().createFocusGroup(List.of(index.focus(role, stack)));
            return (IRecipeLayoutDrawable<?>) index.runtime.getRecipeManager().createRecipeLayoutDrawable((IRecipeCategory) way.category, way.recipe, focus).orElse(null);
        } catch (RuntimeException | LinkageError e) {
            LOG.warn("The crafting guide can't show a page of {}", way.category.getRecipeType().getUid(), e);
            return null;
        }
    }

    /** Compares the open recipe with what the player has. */
    private void supplies() {
        plan = null;
        without.clear();
        missing = "";
        most = 0;
        if (thing == null || ways.isEmpty()) return;
        Map<String, Integer> names = new LinkedHashMap<>();
        CraftingRecipe craft = ways.get(way).craft();
        if (craft != null) {
            List<Ingredient> needs = craft.getIngredients();
            plan = GridFill.plan(needs, stock, 1);
            most = GridFill.most(needs, stock);
            for (int i : plan.missing()) if (needs.get(i).getItems().length > 0) names.merge(needs.get(i).getItems()[0].getHoverName().getString(), 1, Integer::sum);
            if (times > Math.max(1, most)) times(most);
        } else if (layout != null) {
            Map<ItemStack, Integer> left = new HashMap<>();
            for (ItemStack each : stock) if (!each.isEmpty()) left.put(each, each.getCount());
            for (IRecipeSlotView slot : layout.getRecipeSlotsView().getSlotViews(RecipeIngredientRole.INPUT)) {
                List<ItemStack> any = slot.getItemStacks().toList();
                if (any.isEmpty()) continue; // a fluid, or an empty place
                int need = Math.max(1, any.get(0).getCount());
                for (Map.Entry<ItemStack, Integer> each : left.entrySet()) {
                    if (need == 0) break;
                    if (each.getValue() == 0 || any.stream().noneMatch(option -> ItemStack.isSameItem(option, each.getKey()))) continue;
                    int now = Math.min(need, each.getValue());
                    each.setValue(each.getValue() - now);
                    need -= now;
                }
                if (need == 0) continue;
                without.add(slot);
                names.merge(any.get(0).getHoverName().getString(), need, Integer::sum);
            }
        }
        Iterator<Map.Entry<String, Integer>> each = names.entrySet().iterator();
        StringBuilder all = new StringBuilder();
        while (each.hasNext()) {
            Map.Entry<String, Integer> one = each.next();
            all.append(all.isEmpty() ? "" : ", ").append(one.getValue()).append(' ').append(one.getKey());
        }
        missing = all.toString();
    }

    /** Everything a thing is used for. Finding out can take a while for wood or iron, so it goes on over several frames. */
    private final class Uses {
        private final GuideIndex.Thing of;
        private final Iterator<Way> open;
        private final Map<GuideIndex.Thing, Way> found = new LinkedHashMap<>();
        private List<Map.Entry<GuideIndex.Thing, Way>> list = List.of();

        Uses(GuideIndex.Thing of) {
            this.of = of;
            open = ways(of.stack, RecipeIngredientRole.INPUT).iterator();
        }

        List<Map.Entry<GuideIndex.Thing, Way>> list() {
            if (!open.hasNext()) return list;
            long until = System.nanoTime() + 3_000_000;
            while (open.hasNext() && System.nanoTime() < until) {
                Way next = open.next();
                ItemStack out = ItemStack.EMPTY;
                try {
                    if (next.recipe instanceof Recipe<?> recipe) out = recipe.getResultItem(GuideIndex.registries());
                } catch (RuntimeException e) {
                    LOG.debug("No result from {}", next.recipe, e);
                }
                if (out == null || out.isEmpty()) {
                    IRecipeLayoutDrawable<?> page = layout(next, RecipeIngredientRole.INPUT, of.stack);
                    if (page != null) out = page.getRecipeSlotsView().getSlotViews(RecipeIngredientRole.OUTPUT).stream().flatMap(IRecipeSlotView::getItemStacks).findFirst().orElse(ItemStack.EMPTY);
                }
                if (out != null && !out.isEmpty() && !ItemStack.isSameItem(out, of.stack)) found.putIfAbsent(index.find(out), next);
            }
            return list = List.copyOf(found.entrySet());
        }
    }

    // ---- mouse and keyboard

    /** Whether the mouse is on one of the pages or a bookmark. */
    boolean covers(double x, double y) {
        if (!beside) return x >= 69 && x < (thing != null && !ways.isEmpty() ? 573 : 544) && y >= 22 && y < 338;
        return x >= 53 && x < 300 && y >= 28 && y < 332 || thing != null && x >= 306 && x < (ways.isEmpty() ? 524 : 553) && y >= 28 && y < 332;
    }

    void padSpots(studio.boloto.vatracolonies.deck.PadSpots.Out out) {
        for (Spot spot : spots) out.add(spot.x, spot.y, spot.w, spot.h);
    }

    boolean typing() {
        return typing != null;
    }

    boolean picked() {
        return thing != null;
    }

    boolean click(double x, double y, int button) {
        if (!covers(x, y)) {
            focus(null);
            return false;
        }
        if (button != 0) return true;
        for (int k = spots.size() - 1; k >= 0; k--) {
            Spot spot = spots.get(k);
            if (!spot.has(x, y)) continue;
            if (typing != null) {
                EditBox was = typing;
                spot.act.run();
                if (typing == was && !was.isMouseOver(x, y)) focus(null);
            } else spot.act.run();
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1));
            return true;
        }
        focus(null);
        return true;
    }

    boolean scroll(double x, double y, double amount) {
        if (!covers(x, y)) return false;
        boolean right = x >= (beside ? 306 : 320);
        int by = amount > 0 ? -1 : 1;
        if (!right) page = Math.max(0, page + by);
        else if (usedFor) usedPage = Math.max(0, usedPage + by);
        else if (beside && most > 0 && y >= 250 && y < 280) times(times - by);
        else if (ways.size() > 1) turn(Math.floorMod(way + by, ways.size()));
        return true;
    }

    boolean key(int key, int scan, int modifiers) {
        if (typing == null) {
            if (key != GLFW.GLFW_KEY_ESCAPE || !beside || thing == null) return false;
            close();
            return true;
        }
        if (key == GLFW.GLFW_KEY_ESCAPE || key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) focus(null);
        else typing.keyPressed(key, scan, modifiers);
        return true;
    }

    boolean letter(char letter, int modifiers) {
        if (typing == null) return false;
        typing.charTyped(letter, modifiers);
        return true;
    }

    void tick() {
        search.tick();
        amount.tick();
        if (layout != null) layout.tick();
    }
}
