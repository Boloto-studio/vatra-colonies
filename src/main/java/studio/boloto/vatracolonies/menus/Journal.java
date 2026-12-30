package studio.boloto.vatracolonies.menus;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;

/**
 * One book for all quests: the story's (Custom NPCs) and the first steps (FTB Quests, one bookmark per chapter). It opens instead of both mods'
 * windows. The mods still do the work; {@link StoryQuests} and {@link FirstSteps} are the only classes that know them.
 */
final class Journal extends MenuScreen {
    private static final int LEFT = 100, RIGHT = 332, TOP = 70, WIDE = 208, TALL = 242;

    enum State { LOCKED, OPEN, REWARD, DONE }

    record Goal(String text, boolean done) {}

    /** @param stack empty for something that isn't an item; its name says what it is then */
    record Gift(ItemStack stack, int count, Component name) {}

    /**
     * @param x      where it belongs on the map of its chapter
     * @param after  what has to be finished first, while it is locked
     * @param act    takes the reward or ticks the quest off, null if there's nothing to press
     * @param before indexes of the quests this one follows
     */
    record Step(long id, String title, Book.Picture picture, State state, List<Goal> goals, List<Component> about, List<Gift> gifts, String after, float x, float y, boolean big,
                @Nullable Runnable act, List<Integer> before) {}

    record Chapter(String title, List<Step> steps) {}

    /** @param giver whom to talk to when the tasks are done, or nothing */
    record Objective(String title, Component text, boolean optional, boolean done, List<Goal> tasks, List<Gift> gifts, String giver) {}

    /** A quest of the story. Only the objectives the player has reached are in it. */
    record Tale(String id, String line, String title, String about, List<Objective> objectives, boolean done) {}

    // where the player was, for the next time
    private static int page = -1;
    private static String tale = "";
    private static long step;

    private List<Chapter> chapters = List.of();
    private List<Tale> tales = List.of();
    private int[] nodeX = {}, nodeY = {};
    private int read, most, list;
    private long turned = Motion.now();

    Journal(@Nullable Screen before, boolean story) {
        super(ScreenSwap.Kind.JOURNAL, PauseMenu.text("journal"), before);
        look();
        if (story || chapters.isEmpty()) page = 0;
        else if (page < 0) page = tales.stream().anyMatch(t -> !t.done) ? 0 : 1; // the first time; later it opens where it was closed
    }

    static boolean replaces(Screen screen) {
        return isStory(screen) || OtherMods.has("ftbquests") && FirstSteps.is(screen);
    }

    static boolean isStory(Screen screen) {
        return screen.getClass().getName().equals("noppes.npcs.client.gui.player.GuiQuestLog");
    }

    private void look() {
        Player player = net.minecraft.client.Minecraft.getInstance().player;
        List<Tale> all = new ArrayList<>(OtherMods.has("customnpcs") ? StoryQuests.read(player) : List.of());
        if (OtherMods.has("bountiful") && player != null) all.addAll(NoticeBoard.carried(player));
        tales = all;
        chapters = OtherMods.has("ftbquests") ? FirstSteps.read() : List.of();
        if (page > chapters.size()) page = 0;
    }

    /** Everything that can change while the book is open. */
    private int state() {
        int hash = tales.size();
        for (Tale each : tales) for (Objective o : each.objectives) hash = (hash * 31 + each.id.hashCode() + each.title.hashCode()) * 31 + o.tasks.hashCode() + o.title.hashCode() + (o.done ? 1 : 0);
        for (Chapter each : chapters) for (Step s : each.steps) hash = hash * 31 + s.state.ordinal() + s.goals.hashCode();
        return hash;
    }

    @Override
    public void tick() {
        if (++read % 10 != 0) return;
        int before = state();
        look();
        if (state() != before) rebuildWidgets();
    }

    @Nullable
    private Step step() {
        if (page < 1 || page > chapters.size()) return null;
        List<Step> steps = chapters.get(page - 1).steps;
        for (Step each : steps) if (each.id == step) return each;
        for (State first : new State[]{State.REWARD, State.OPEN}) for (Step each : steps) if (each.state == first) return each;
        return steps.isEmpty() ? null : steps.get(0);
    }

    @Nullable
    private Tale tale() {
        for (Tale each : tales) if (each.id.equals(tale)) return each;
        for (Tale each : tales) if (!each.done) return each;
        return tales.isEmpty() ? null : tales.get(0);
    }

    // ---- buttons

    @Override
    protected void build() {
        addRenderableWidget(new Book.Mark(50, 72, Book.item(Items.WRITABLE_BOOK), PauseMenu.text("journal.story"), page == 0, () -> turn(0)));
        for (int k = 0; k < chapters.size(); k++) {
            int to = k + 1;
            addRenderableWidget(new Book.Mark(50, 100 + k * 28, Book.item(Items.COMPASS), Component.literal(chapters.get(k).title), page == to, () -> turn(to)));
        }
        if (page == 0) story();
        else map();
        BookTabs.of(100, 20, BookTabs.Tab.JOURNAL, before).forEach(this::addRenderableWidget);
    }

    private void turn(int to) {
        if (page == to) return;
        page = to;
        list = 0;
        turned = Motion.now();
        rebuildWidgets();
    }

    /** The lines with their quests; the line's name stands above its first one. */
    private void story() {
        Tale open = tale();
        int y = TOP + 31;
        names.clear();
        for (int k = list; k < tales.size(); k++) {
            Tale each = tales.get(k);
            boolean first = k == list || !each.line.equals(tales.get(k - 1).line);
            if (y + (first ? 13 : 0) + 30 > TOP + TALL) break;
            if (first) {
                names.add(new Name(each.line, y));
                y += 13;
            }
            Objective now = each.objectives.stream().filter(o -> !o.done && !o.optional).findFirst().orElse(null);
            String under = each.done ? PauseMenu.text("journal.finished").getString() : now == null ? "" : now.title;
            addRenderableWidget(new Book.Row(LEFT - 3, y, 214, 30, Component.literal(each.title), each == open, (g, w, h) -> {
                Art.text(g, Art.shorten(each.title, w - 26), 6, 5, Book.INK, 0);
                Art.text(g, Art.shorten(under, w - 26), 6, 16, each.done ? Book.GREEN : Book.SOFT, 0);
                Book.check(g, w - 16, 10, each.done);
            }, () -> {
                tale = each.id;
                most = 0;
                rebuildWidgets();
            }));
            y += 33;
        }
    }

    private record Name(String text, int y) {}

    private final List<Name> names = new ArrayList<>();

    private void map() {
        List<Step> steps = chapters.get(page - 1).steps;
        Step open = step();
        float x0 = Float.MAX_VALUE, y0 = x0, x1 = -x0, y1 = -x0;
        for (Step s : steps) {
            x0 = Math.min(x0, s.x);
            x1 = Math.max(x1, s.x);
            y0 = Math.min(y0, s.y);
            y1 = Math.max(y1, s.y);
        }
        // the quests keep their places from the mod's map, as far apart as the page allows
        float sx = Math.min(16.2f, (WIDE - 24) / Math.max(1, x1 - x0)), sy = Math.min(22, (TALL - 24) / Math.max(1, y1 - y0));
        nodeX = new int[steps.size()];
        nodeY = new int[steps.size()];
        for (int k = 0; k < steps.size(); k++) {
            Step s = steps.get(k);
            nodeX[k] = LEFT + Math.round((s.x - x0) * sx);
            nodeY[k] = TOP + Math.round((TALL - 24 - (y1 - y0) * sy) / 2 + (s.y - y0) * sy);
            addRenderableWidget(new Node(nodeX[k], nodeY[k], s, s == open, () -> {
                step = s.id;
                rebuildWidgets();
            }));
        }
        if (open != null && open.act != null) {
            Runnable act = open.act;
            addRenderableWidget(new TextButton(RIGHT + 44, 292, 120, PauseMenu.text(open.state == State.REWARD ? "journal.take" : "journal.go"), act).red(true));
        }
    }

    // ---- drawing

    @Override
    protected void behind(GuiGraphics g) {
        g.fill(0, 0, width, height, 0xA8140A05);
    }

    @Override
    protected void below(GuiGraphics g, int mouseX, int mouseY) {
        Book.open(g, 74, 46, 492, 294, 320);
        g.flush();
        if (page == 0) drawStory(g);
        else drawMap(g);
    }

    private void heading(GuiGraphics g, String title, String under) {
        Book.title(g, title, RIGHT, TOP, WIDE);
        Art.text(g, Art.shorten(under, WIDE), RIGHT, TOP + 19, Book.SOFT, 0);
        Book.divider(g, RIGHT, TOP + 31, WIDE);
    }

    private void drawStory(GuiGraphics g) {
        Book.title(g, PauseMenu.text("journal.story").getString(), LEFT, TOP, WIDE);
        Book.divider(g, LEFT, TOP + 20, WIDE);
        if (tales.isEmpty()) {
            Book.words(g, font.split(PauseMenu.text("journal.empty"), WIDE), LEFT, TOP + 40, Book.SOFT);
            return;
        }
        for (Name name : names) Art.text(g, Art.shorten(name.text, WIDE), LEFT, name.y + 2, Book.RED, 0);

        Tale open = tale();
        heading(g, open.title, open.line);
        List<Bit> bits = bits(open);
        int bottom = TOP + TALL - 14, last = bits.size(), room = bottom - TOP - 45;
        for (int sum = 0; last > 0 && sum + bits.get(last - 1).height <= room; last--) sum += bits.get(last - 1).height;
        most = Math.max(0, Math.min(most, last));
        int y = TOP + 45, k = most;
        for (; k < bits.size() && y + bits.get(k).height <= bottom; k++) {
            bits.get(k).look.draw(g, y);
            y += bits.get(k).height;
        }
        if (k < bits.size()) Art.text(g, PauseMenu.text("journal.more").getString(), RIGHT, TOP + TALL - 11, Book.SOFT, 0);
    }

    /** A piece of the right page, so that long quests can be scrolled piece by piece. */
    private record Bit(int height, Look look) {
        interface Look {
            void draw(GuiGraphics g, int y);
        }
    }

    private void write(List<Bit> to, Component text, int in, int color) {
        for (FormattedCharSequence line : font.split(text, WIDE - in)) to.add(new Bit(10, (g, y) -> Art.text(g, line, RIGHT + in, y, color, 0)));
    }

    /** What the quest is about, then its objectives: finished ones as one line, the current ones with their tasks. */
    private List<Bit> bits(Tale quest) {
        List<Bit> bits = new ArrayList<>();
        if (!quest.about.isBlank()) {
            write(bits, Component.literal(quest.about), 0, Book.INK);
            gap(bits, 7);
        }
        for (Objective each : quest.objectives) {
            Component title = each.optional ? PauseMenu.text("journal.optional", each.title) : Component.literal(each.title);
            bits.add(new Bit(0, (g, y) -> Book.check(g, RIGHT, y - 1, each.done)));
            write(bits, title, 15, each.done ? Book.SOFT : Book.RED);
            if (each.done) {
                gap(bits, 4);
                continue;
            }
            gap(bits, 2);
            if (!each.text.getString().isBlank()) {
                write(bits, each.text, 15, Book.INK);
                gap(bits, 4);
            }
            for (Goal task : each.tasks) {
                bits.add(new Bit(0, (g, y) -> {
                    g.fill(RIGHT + 16, y + 1, RIGHT + 21, y + 6, task.done ? 0xFF4C6C52 : 0xFF936946);
                    if (!task.done) g.fill(RIGHT + 17, y + 2, RIGHT + 20, y + 5, 0xFFFFF0D8);
                }));
                write(bits, Component.literal(task.text), 27, task.done ? Book.SOFT : Book.INK);
                gap(bits, 2);
            }
            if (!each.giver.isEmpty()) write(bits, PauseMenu.text("journal.return", each.giver), 15, Book.SOFT);
            if (!each.gifts.isEmpty()) bits.add(new Bit(40, (g, y) -> gifts(g, each.gifts, y + 3)));
            gap(bits, 6);
        }
        if (!quest.done && quest.objectives.stream().allMatch(o -> o.done || o.optional)) write(bits, PauseMenu.text("journal.next"), 0, Book.SOFT);
        return bits;
    }

    private static void gap(List<Bit> bits, int height) {
        bits.add(new Bit(height, (g, y) -> {}));
    }

    private int goals(GuiGraphics g, List<Goal> goals, int y) {
        Book.line(g, PauseMenu.text("journal.todo"), RIGHT, y, Book.RED);
        y += 14;
        for (Goal goal : goals) {
            Book.check(g, RIGHT, y - 1, goal.done);
            y = Book.words(g, font.split(Component.literal(goal.text), WIDE - 16), RIGHT + 15, y, goal.done ? Book.SOFT : Book.INK) + 4;
        }
        return y;
    }

    private int gifts(GuiGraphics g, List<Gift> gifts, int y) {
        Book.line(g, PauseMenu.text("journal.reward"), RIGHT, y, Book.RED);
        int x = RIGHT, row = y + 13;
        for (Gift gift : gifts) {
            if (gift.stack.isEmpty()) {
                int w = font.width(gift.name) + 8;
                if (x > RIGHT && x + w > RIGHT + WIDE) {
                    x = RIGHT;
                    row += 20;
                }
                Art.text(g, Art.shorten(gift.name.getString(), WIDE), x, row + 5, Book.INK, 0);
                x += w;
            } else {
                if (x + 18 > RIGHT + WIDE) {
                    x = RIGHT;
                    row += 20;
                }
                Art.picture(g, Art.SLOT, x, row, 18, 18);
                g.renderItem(gift.stack, x + 1, row + 1);
                g.renderItemDecorations(font, gift.stack, x + 1, row + 1, gift.count > 1 ? Integer.toString(gift.count) : null);
                shown.add(new Shown(x, row, gift));
                x += 20;
            }
        }
        return row + 24;
    }

    private record Shown(int x, int y, Gift gift) {}

    private final List<Shown> shown = new ArrayList<>();

    @Override
    protected void above(GuiGraphics g, int mouseX, int mouseY) {
        for (Shown each : shown) {
            if (mouseX < each.x || mouseY < each.y || mouseX >= each.x + 18 || mouseY >= each.y + 18) continue;
            g.pose().pushPose();
            g.pose().translate(0, 0, 100);
            g.renderTooltip(font, each.gift.stack, mouseX, mouseY);
            g.pose().popPose();
        }
        shown.clear();
        // the page settles in after turning it
        float bright = 1 - Motion.part(turned, 0, 160);
        if (bright > 0) g.fill(88, 60, 552, 322, (int) (Math.ceil(bright * 4) / 4 * 200) << 24 | 0xFFDCC1);
    }

    private void drawMap(GuiGraphics g) {
        List<Step> steps = chapters.get(page - 1).steps;
        for (int k = 0; k < steps.size(); k++) for (int from : steps.get(k).before) path(g, steps.get(k), from, k);
        Step open = step();
        if (open == null) {
            Book.words(g, font.split(PauseMenu.text("journal.pick"), WIDE), RIGHT, TOP + 40, Book.SOFT);
            return;
        }
        heading(g, open.title, chapters.get(page - 1).title);
        int y = goals(g, open.goals, TOP + 46) + 10;
        if (!open.about.isEmpty()) {
            Book.line(g, PauseMenu.text("journal.tip"), RIGHT, y, Book.RED);
            y += 13;
            for (Component line : open.about) y = Book.words(g, font.split(line, WIDE), RIGHT, y, Book.INK);
            y += 10;
        }
        if (!open.gifts.isEmpty()) gifts(g, open.gifts, y);
        if (open.act != null) return;
        String last = switch (open.state) {
            case LOCKED -> PauseMenu.text("journal.after", open.after).getString();
            case DONE -> PauseMenu.text("journal.taken").getString();
            default -> PauseMenu.text("journal.itself").getString();
        };
        Art.text(g, Art.shorten(last, WIDE), RIGHT, TOP + TALL - 16, open.state == State.DONE ? Book.GREEN : Book.SOFT, 0);
    }

    /** From one quest to the next: stitches along a line, or along a trunk when they aren't side by side. */
    private void path(GuiGraphics g, Step to, int from, int k) {
        int x0 = nodeX[from] + 24, y0 = nodeY[from] + 11, x1 = nodeX[k], y1 = nodeY[k] + 11;
        if (y0 == y1) {
            int color = to.state == State.LOCKED ? 0xFFC79A78 : 0xFF4C6C52;
            for (int x = x0 + 1; x < x1; x += 3) g.fill(x, y0, Math.min(x + 2, x1), y0 + 3, color);
            return;
        }
        int bend = Math.max(x0, x1 - 6), color = 0xFFA97A58;
        g.fill(x0, y0 + 1, bend + 1, y0 + 2, color);
        g.fill(bend, Math.min(y0, y1) + 1, bend + 1, Math.max(y0, y1) + 2, color);
        g.fill(bend, y1 + 1, x1, y1 + 2, color);
    }

    private static final class Node extends Wood {
        private final Step step;
        private final boolean on;

        Node(int x, int y, Step step, boolean on, Runnable action) {
            super(x - (step.big ? 2 : 0), y - (step.big ? 2 : 0), step.big ? 28 : 24, step.big ? 28 : 24, Component.literal(step.title), action);
            this.step = step;
            this.on = on;
            tip = getMessage();
        }

        @Override
        protected boolean lifts() {
            return false;
        }

        @Override
        protected void draw(GuiGraphics g, int mouseX, int mouseY) {
            State state = step.state;
            if (on) Book.frame(g, -2, -2, width + 4, height + 4, Book.RED);
            if (lit()) g.setColor(1.1f, 1.1f, 1.1f, 1);
            Book.node(g, step.big ? "goal" : "task", state == State.LOCKED ? "no" : state == State.DONE ? "done" : "now", 0, 0);
            int in = (width - 16) / 2;
            step.picture.draw(g, in, in);
            g.flush();
            g.setColor(1, 1, 1, 1);
            g.pose().pushPose();
            g.pose().translate(0, 0, 200);
            if (state == State.LOCKED) g.fill(in, in, in + 16, in + 16, 0x99DDB594);
            if (state == State.DONE) Book.seal(g, width - 7, height - 7);
            else if (state == State.REWARD && (Motion.still() || Motion.now() / 500 % 2 == 0)) {
                g.fill(width - 6, -3, width + 2, 5, Art.DARK);
                g.fill(width - 5, -2, width + 1, 4, Art.GOLD);
                g.fill(width - 5, -2, width + 1, -1, Art.PALE_GOLD);
            }
            g.pose().popPose();
        }
    }

    // ---- the rest

    @Override
    public boolean mouseScrolled(double x, double y, double amount) {
        if (page != 0) return false;
        int by = amount > 0 ? -1 : 1;
        if (fit.toX(x) > 320) most = Math.max(0, most + by);
        else {
            list = Math.max(0, Math.min(Math.max(0, tales.size() - 5), list + by));
            rebuildWidgets();
        }
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        KeyMapping quests = OtherMods.key("key.ftbquests.quests");
        if (minecraft.options.keyInventory.matches(key, scan) || quests != null && quests.matches(key, scan)) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    /** Rewards come from the server, which stands still while a single-player world is paused. */
    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
