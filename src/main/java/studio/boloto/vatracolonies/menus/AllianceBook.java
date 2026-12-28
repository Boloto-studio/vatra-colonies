package studio.boloto.vatracolonies.menus;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * One book for the game's factions (Custom NPCs) and the players' alliances (which Recruits calls factions). What it needs from those mods is
 * in {@link Standings} and {@link Alliances}, so that the book also opens with only one of them.
 */
public final class AllianceBook extends MenuScreen {
    /** What people of a faction think of the player. @param at from 0 to 1 */
    record Standing(int id, String name, int color, Mood mood, float at) {}

    enum Mood {
        ENEMIES(Book.RED), NEUTRAL(Book.SOFT), FRIENDS(Book.GREEN);

        final int color;

        Mood(int color) {
            this.color = color;
        }
    }

    /** Draws a flag into a place of this size. */
    interface Flag {
        void draw(GuiGraphics g, int x, int y, int w, int h);
    }

    record Alliance(String id, String name, String leader, Flag flag, int members, int most, Mood relation, boolean own, boolean asked) {}

    record Member(String name, @Nullable ResourceLocation skin, boolean leader, boolean online, boolean self) {}

    /** @param requests names of players who want to join */
    record Own(Alliance alliance, boolean leads, boolean mayEdit, int land, int soldiers, List<Member> members, List<String> requests) {}

    private static final int LEFT = 100, RIGHT = 332, TOP = 70, WIDE = 208, ROWS = 5;
    private static int page;

    private List<Standing> standings = List.of();
    private List<Alliance> alliances = List.of();
    @Nullable
    private Own own;
    private int faction = -1, scroll;
    private String alliance = "", search = "", known = "", sure = "";
    private boolean requests;
    private EditBox box;

    /** @param start which page, or -1 for the last one */
    AllianceBook(@Nullable Screen before, int start) {
        super(ScreenSwap.Kind.FACTIONS, PauseMenu.text("factions"), before instanceof AllianceBook book ? book.before : before);
        if (start >= 0) page = start;
        if (page == 0 && !OtherMods.has("customnpcs")) page = 2;
        if (page > 0 && !OtherMods.has("recruits")) page = 0;
    }

    static boolean replaces(Screen screen) {
        String name = screen.getClass().getName();
        return name.equals("noppes.npcs.client.gui.player.GuiFaction") || name.equals("com.talhanation.recruits.client.gui.faction.TeamMainScreen");
    }

    static AllianceBook inPlaceOf(Screen usual, @Nullable Screen before) {
        return new AllianceBook(before, usual.getClass().getName().startsWith("noppes") ? 0 : 1);
    }

    private static Component say(String key, Object... with) {
        return PauseMenu.text("factions." + key, with);
    }

    // ---- what is in it

    private void read() {
        standings = OtherMods.has("customnpcs") ? Standings.read(minecraft.player) : List.of();
        alliances = OtherMods.has("recruits") ? Alliances.all() : List.of();
        own = OtherMods.has("recruits") ? Alliances.own(minecraft.player) : null;
        known = standings + "" + alliances.stream().map(a -> a.id + a.name + a.leader + a.members + a.relation + a.own + a.asked).toList()
                + (own == null ? "" : own.leads + " " + own.land + " " + own.soldiers + own.members + own.requests);
    }

    /** The server sends changes while the book is open. */
    @Override
    public void tick() {
        if (box != null) box.tick();
        if (minecraft.player.tickCount % 10 != 0) return;
        String old = known;
        read();
        if (!old.equals(known)) rebuildWidgets();
    }

    private void turn(int to) {
        page = to;
        scroll = 0;
        sure = "";
        requests = false;
        rebuildWidgets();
    }

    private void refresh() {
        sure = "";
        rebuildWidgets();
    }

    private List<Alliance> found() {
        String look = search.toLowerCase(Locale.ROOT).strip();
        return alliances.stream().filter(a -> a.name.toLowerCase(Locale.ROOT).contains(look) || a.leader.toLowerCase(Locale.ROOT).contains(look)).toList();
    }

    @Nullable
    private Alliance picked() {
        for (Alliance each : alliances) if (each.id.equals(alliance)) return each;
        return null;
    }

    @Nullable
    private Standing standing() {
        for (Standing each : standings) if (each.id == faction) return each;
        return standings.isEmpty() ? null : standings.get(0);
    }

    // ---- buttons

    @Override
    protected void build() {
        read();
        box = null;
        int at = 0;
        if (OtherMods.has("customnpcs")) mark(at++, 0, "ic_shield", say("standings"));
        if (OtherMods.has("recruits")) {
            mark(at++, 1, "ic_alliance", say("own"));
            mark(at, 2, "ic_all", say("all"));
        }
        BookTabs.of(100, 20, BookTabs.Tab.FACTIONS, before).forEach(this::addRenderableWidget);
        if (page == 0) factions();
        else if (page == 1) ownAlliance();
        else all();
    }

    private void mark(int row, int to, String icon, Component name) {
        addRenderableWidget(new Book.Mark(50, 72 + row * 28, Book.picture(icon), name, page == to, () -> turn(to)));
    }

    /** A button that has to be clicked twice. */
    private TextButton twice(int x, int y, int w, String key, Runnable action) {
        boolean asked = sure.equals(key);
        return new TextButton(x, y, w, say(asked ? "sure" : key), () -> {
            if (asked) {
                sure = "";
                action.run();
                rebuildWidgets();
            } else {
                sure = key;
                rebuildWidgets();
            }
        }).red(asked);
    }

    private void factions() {
        Standing open = standing();
        scroll = Math.max(0, Math.min(scroll, standings.size() - ROWS));
        for (int k = 0; k < Math.min(ROWS, standings.size()); k++) {
            Standing each = standings.get(k + scroll);
            addRenderableWidget(new Book.Row(LEFT - 3, TOP + 34 + k * 42, 214, 38, Component.literal(each.name), each == open, (g, w, h) -> {
                cloth(g, 6, 8, 16, 22, each.color);
                String mood = say("mood." + each.mood.name().toLowerCase(Locale.ROOT)).getString();
                Art.text(g, Art.shorten(each.name, w - 36), 30, 6, Book.INK, 0);
                Book.right(g, mood, w - 6, 20, each.mood.color);
                scale(g, 31, 20, Math.min(120, w - 46 - font.width(mood)), each.at);
            }, () -> {
                faction = each.id;
                refresh();
            }));
        }
    }

    private void ownAlliance() {
        if (own == null) {
            addRenderableWidget(new TextButton(LEFT, TOP + 130, 100, say("start"), () -> Alliances.edit(minecraft.player)).red(true));
            addRenderableWidget(new TextButton(LEFT + 104, TOP + 130, 106, say("look"), () -> turn(2)));
            return;
        }
        TextButton land = new TextButton(LEFT, TOP + 130, 100, say("land_map"), () -> OtherMods.press("gui.xaero_open_map"));
        land.active = OtherMods.has("xaeroworldmap");
        addRenderableWidget(land.tip(say(own.leads ? "land_map.leader" : "land_map.tip")));
        addRenderableWidget(new TextButton(LEFT + 104, TOP + 130, 106, say("relations"), () -> turn(2)).tip(say("relations.tip")));
        TextButton banner = new TextButton(LEFT, TOP + 156, 100, say("banner"), () -> Alliances.edit(minecraft.player));
        banner.active = own.leads && own.mayEdit;
        addRenderableWidget(banner.tip(say(own.leads ? "banner.tip" : "leader_only")));
        boolean alone = own.alliance.members <= 1 && own.members.size() <= 1;
        String next = own.members.stream().filter(m -> m.online && !m.self).map(Member::name).findFirst().orElse(null);
        TextButton leave = twice(LEFT + 104, TOP + 156, 106, own.leads && alone ? "end" : "leave", () -> Alliances.leave(own.leads && !alone ? next : null)).red(true);
        // Recruits would end the whole alliance if its leader left while nobody else is online
        leave.active = !own.leads || alone || next != null;
        addRenderableWidget(leave.tip(!leave.active ? say("leave.nobody") : own.leads && alone ? say("end.tip") : own.leads ? say("leave.leader", next) : say("leave.tip")));

        if (requests) {
            for (int k = 0; k < Math.min(6, own.requests.size()); k++) {
                String name = own.requests.get(k);
                TextButton accept = new TextButton(RIGHT + 128, TOP + 32 + k * 28, 80, say("accept"), () -> Alliances.accept(name));
                accept.active = minecraft.getConnection().getPlayerInfo(name) != null && own.alliance.members < own.alliance.most;
                addRenderableWidget(accept.tip(say(accept.active ? "accept.tip" : own.alliance.members < own.alliance.most ? "accept.away" : "full")));
            }
            addRenderableWidget(new TextButton(RIGHT + 44, TOP + 222, 120, say("back"), () -> {
                requests = false;
                refresh();
            }));
            return;
        }
        for (int k = 0; k < Math.min(7, own.members.size()); k++) {
            Member member = own.members.get(k);
            if (!own.leads || member.self || member.leader || !member.online) continue;
            String key = "remove:" + member.name;
            boolean asked = sure.equals(key);
            addRenderableWidget(new Link(RIGHT + WIDE, TOP + 38 + k * 26, say(asked ? "sure" : "remove"), () -> {
                sure = asked ? "" : key;
                if (asked) Alliances.remove(member.name);
                rebuildWidgets();
            }));
        }
        if (own.leads) addRenderableWidget(new TextButton(RIGHT + 29, TOP + 222, 150, own.requests.isEmpty() ? say("requests") : say("requests.some", own.requests.size()), () -> {
            requests = true;
            refresh();
        }).red(!own.requests.isEmpty()));
    }

    private void all() {
        box = addRenderableWidget(new EditBox(font, LEFT + 5, TOP + 25, WIDE - 10, 12, say("search")) {
            @Override
            public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
                g.fill(getX() - 5, getY() - 5, getX() + width + 5, getY() + 12, 0xFF936946);
                g.fill(getX() - 4, getY() - 4, getX() + width + 4, getY() + 11, 0xFFFFF0D8);
                String text = getValue();
                Art.text(g, text.isEmpty() && !isFocused() ? say("search").getString() : text, getX(), getY(), text.isEmpty() ? Book.SOFT : Book.INK, 0);
                int caret = getX() + font.width(text.substring(0, Math.min(text.length(), getCursorPosition())));
                if (isFocused() && Motion.now() / 500 % 2 == 0) g.fill(caret, getY() - 1, caret + 1, getY() + 9, Book.INK);
            }
        });
        box.setBordered(false);
        box.setMaxLength(32);
        box.setValue(search);
        box.setResponder(text -> {
            if (text.equals(search)) return;
            search = text;
            scroll = 0;
            rebuildWidgets();
            setFocused(box);
        });
        List<Alliance> found = found();
        if (picked() == null) alliance = own != null ? own.alliance.id : found.isEmpty() ? "" : found.get(0).id;
        scroll = Math.max(0, Math.min(scroll, found.size() - ROWS));
        for (int k = 0; k < Math.min(ROWS, found.size()); k++) {
            Alliance each = found.get(k + scroll);
            addRenderableWidget(new Book.Row(LEFT - 3, TOP + 46 + k * 32, 214, 30, Component.literal(each.name), each.id.equals(alliance), (g, w, h) -> {
                each.flag.draw(g, 8, 4, 11, 22);
                String side = each.own ? say("yours").getString() : each.relation == Mood.NEUTRAL ? say("count", each.members, each.most).getString() : say("mood." + each.relation.name().toLowerCase(Locale.ROOT)).getString();
                Book.right(g, side, w - 6, 11, each.own ? Book.GREEN : each.relation.color);
                Art.text(g, Art.shorten(each.name, w - 44 - font.width(side)), 30, 6, Book.INK, 0);
                Art.text(g, Art.shorten(say("led", each.leader).getString(), w - 44 - font.width(side)), 30, 17, Book.SOFT, 0);
            }, () -> {
                alliance = each.id;
                refresh();
            }));
        }
        if (own == null) addRenderableWidget(new TextButton(LEFT + 44, TOP + 222, 120, say("start"), () -> Alliances.edit(minecraft.player)).tip(say("start.tip")));

        Alliance open = picked();
        if (open == null || open.own) return;
        if (own == null) {
            TextButton join = new TextButton(RIGHT + 44, TOP + 222, 120, say(open.asked ? "asked" : open.members >= open.most ? "full" : "join"), () -> Alliances.ask(minecraft.player, open.id)).red(true);
            join.active = !open.asked && open.members < open.most;
            addRenderableWidget(join);
        } else if (own.leads) {
            if (open.relation == Mood.NEUTRAL) {
                addRenderableWidget(twice(RIGHT, TOP + 222, 100, "war", () -> Alliances.relation(open.id, Mood.ENEMIES)).red(true));
                addRenderableWidget(new TextButton(RIGHT + 108, TOP + 222, 100, say("friends"), () -> Alliances.relation(open.id, Mood.FRIENDS)).tip(say("friends.tip")));
            } else addRenderableWidget(twice(RIGHT + 34, TOP + 222, 140, open.relation == Mood.ENEMIES ? "peace" : "part", () -> Alliances.relation(open.id, Mood.NEUTRAL)));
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
        if (page == 0) drawFactions(g);
        else if (page == 1) drawOwn(g);
        else drawAll(g);
    }

    private void head(GuiGraphics g, Component title, int x) {
        Book.title(g, title.getString(), x, TOP - 2, WIDE);
        Book.divider(g, x, TOP + 18);
    }

    private void drawFactions(GuiGraphics g) {
        head(g, say("standings"), LEFT);
        Standing open = standing();
        if (open == null) {
            Book.words(g, font.split(say("nobody"), WIDE), LEFT, TOP + 36, Book.SOFT);
            return;
        }
        more(g, standings.size());
        cloth(g, RIGHT + 2, TOP + 2, 16, 22, open.color);
        Book.title(g, open.name, RIGHT + 26, TOP + 2, WIDE - 26);
        Book.divider(g, RIGHT, TOP + 30);
        String mood = open.mood.name().toLowerCase(Locale.ROOT);
        Book.line(g, say("mood." + mood), RIGHT, TOP + 46, open.mood.color);
        int y = Book.words(g, font.split(say("mood." + mood + ".text"), WIDE), RIGHT, TOP + 58, Book.INK) + 12;
        Book.line(g, say("changes"), RIGHT, y, Book.RED);
        Book.line(g, say("quests"), RIGHT, y + 14, Book.INK);
        Book.right(g, say("better").getString(), RIGHT + WIDE, y + 14, Book.GREEN);
        Book.line(g, say("hurting"), RIGHT, y + 28, Book.INK);
        Book.right(g, say("worse").getString(), RIGHT + WIDE, y + 28, Book.RED);
    }

    private void drawOwn(GuiGraphics g) {
        if (own == null) {
            head(g, say("own"), LEFT);
            Book.words(g, font.split(say("none"), WIDE), LEFT, TOP + 38, Book.INK);
            head(g, say("why"), RIGHT);
            int y = TOP + 38;
            for (int k = 0; k < 4; k++) {
                Art.picture(g, Art.of("bead"), RIGHT + 1, y + 2, 7, 6);
                y = Book.words(g, font.split(say("why." + k), WIDE - 14), RIGHT + 14, y, Book.INK) + 6;
            }
            return;
        }
        Alliance mine = own.alliance;
        mine.flag.draw(g, LEFT + 6, TOP + 2, 24, 48);
        Book.title(g, mine.name, LEFT + 44, TOP + 2, WIDE - 44);
        Art.text(g, Art.shorten(say("led_long", mine.leader).getString(), WIDE - 44), LEFT + 44, TOP + 22, Book.SOFT, 0);
        Book.line(g, say("count_long", mine.members, mine.most), LEFT + 44, TOP + 34, Book.SOFT);
        Book.divider(g, LEFT, TOP + 54);
        Book.line(g, say("land"), LEFT, TOP + 72, Book.INK);
        Book.right(g, say(own.land == 1 ? "chunk" : "chunks", own.land).getString(), LEFT + WIDE, TOP + 72, Book.SOFT);
        Book.line(g, say("soldiers"), LEFT, TOP + 87, Book.INK);
        Book.right(g, Integer.toString(own.soldiers), LEFT + WIDE, TOP + 87, Book.SOFT);

        head(g, say(requests ? "requests" : "members"), RIGHT);
        if (requests) {
            if (own.requests.isEmpty()) Book.words(g, font.split(say("requests.none"), WIDE), RIGHT, TOP + 38, Book.SOFT);
            for (int k = 0; k < Math.min(6, own.requests.size()); k++) Art.text(g, Art.shorten(own.requests.get(k), 120), RIGHT, TOP + 38 + k * 28, Book.INK, 0);
            return;
        }
        for (int k = 0; k < Math.min(7, own.members.size()); k++) {
            Member member = own.members.get(k);
            int y = TOP + 36 + k * 26;
            g.fill(RIGHT + 1, y - 1, RIGHT + 19, y + 17, Art.DARK);
            if (member.skin != null) PlayerFaceRenderer.draw(g, member.skin, RIGHT + 2, y, 16);
            else g.fill(RIGHT + 2, y, RIGHT + 18, y + 16, 0xFF7A4F33);
            Art.text(g, Art.shorten(member.name, 130), RIGHT + 26, y - 1, Book.INK, 0);
            Component role = say(member.leader ? "leader" : "member");
            Book.line(g, member.online ? role : say("away", role), RIGHT + 26, y + 9, Book.SOFT);
        }
    }

    private void drawAll(GuiGraphics g) {
        Book.title(g, say("all").getString(), LEFT, TOP - 2, WIDE);
        List<Alliance> found = found();
        if (found.isEmpty()) Book.words(g, font.split(say(alliances.isEmpty() ? "all.none" : "all.not_found"), WIDE), LEFT, TOP + 50, Book.SOFT);
        more(g, found.size());
        Alliance open = picked();
        if (open == null) return;
        open.flag.draw(g, RIGHT + 4, TOP - 2, 14, 28);
        Book.title(g, open.name, RIGHT + 26, TOP + 2, WIDE - 26);
        Book.divider(g, RIGHT, TOP + 30);
        Art.text(g, Art.shorten(say("led", open.leader).getString(), WIDE), RIGHT, TOP + 46, Book.INK, 0);
        Book.line(g, say("count_long", open.members, open.most), RIGHT, TOP + 60, Book.INK);
        if (own != null && !open.own) {
            Book.line(g, say("between"), RIGHT, TOP + 84, Book.RED);
            Book.words(g, font.split(say("between." + open.relation.name().toLowerCase(Locale.ROOT)), WIDE), RIGHT, TOP + 97, Book.INK);
            if (!own.leads) Book.words(g, font.split(say("between.leader"), WIDE), RIGHT, TOP + 226, Book.SOFT);
        } else if (own == null) Book.words(g, font.split(say(open.asked ? "join.waiting" : "join.text"), WIDE), RIGHT, TOP + 84, Book.SOFT);
        else Book.line(g, say("this_is_yours"), RIGHT, TOP + 84, Book.GREEN);
    }

    /** That the list can be scrolled. */
    private void more(GuiGraphics g, int count) {
        if (count <= ROWS) return;
        int room = page == 0 ? 206 : 158, y = TOP + (page == 0 ? 34 : 46), size = room * ROWS / count, at = (room - size) * scroll / (count - ROWS);
        g.fill(LEFT + 212, y, LEFT + 214, y + room, 0xFFD3AA8A);
        g.fill(LEFT + 212, y + at, LEFT + 214, y + at + size, 0xFF936946);
    }

    /** From red over brown to green, with a marker. */
    private static void scale(GuiGraphics g, int x, int y, int w, float at) {
        g.fill(x - 1, y - 1, x + w + 1, y + 9, Art.DARK);
        int[] colors = {0xFF93171D, 0xFFAD8854, 0xFF4C6C52}, light = {0xFFCC443B, 0xFFC19759, 0xFF6E9071}, dark = {0xFF600016, 0xFF845937, 0xFF203A25};
        for (int k = 0; k < 3; k++) {
            int from = x + w * k / 3, to = x + w * (k + 1) / 3;
            g.fill(from, y, to, y + 8, colors[k]);
            g.fill(from, y, to, y + 1, light[k]);
            g.fill(from, y + 7, to, y + 8, dark[k]);
        }
        int m = x + Math.round(at * (w - 4));
        g.fill(m - 1, y - 4, m + 5, y + 12, Art.DARK);
        g.fill(m, y - 3, m + 4, y + 11, Art.PALE_GOLD);
        g.fill(m + 3, y - 3, m + 4, y + 11, 0xFFE0AC48);
    }

    /** A plain cloth in a faction's colour. */
    private static void cloth(GuiGraphics g, int x, int y, int w, int h, int color) {
        for (int k = 0; k < w; k++) {
            int cut = Math.min(k, w - 1 - k) / 2, end = y + h - cut;
            g.fill(x + k, y, x + k + 1, end, k == 0 || k == w - 1 ? Art.DARK : k == 1 ? mix(color, 0xFFFFFF, .3f) : k > w - 4 ? mix(color, 0, .3f) : k > 4 && k < w - 5 ? 0xFFFFE9A8 : 0xFF000000 | color);
            g.fill(x + k, end - 1, x + k + 1, end, Art.DARK);
        }
        g.fill(x - 1, y - 1, x + w + 1, y + 1, 0xFF845937);
    }

    private static int mix(int color, int with, float part) {
        int out = 0xFF;
        for (int at = 16; at >= 0; at -= 8) out = out << 8 | Math.round((color >> at & 255) * (1 - part) + (with >> at & 255) * part);
        return out;
    }

    /** Small red words that can be clicked. {@code right} is where they end. */
    private static final class Link extends Wood {
        Link(int right, int y, Component text, Runnable action) {
            super(right - net.minecraft.client.Minecraft.getInstance().font.width(text), y, net.minecraft.client.Minecraft.getInstance().font.width(text), 11, text, action);
        }

        @Override
        protected boolean lifts() {
            return false;
        }

        @Override
        protected void draw(GuiGraphics g, int mouseX, int mouseY) {
            Art.text(g, getMessage().getString(), 0, 1, lit() ? 0xFFCC443B : Book.RED, 0);
            g.fill(0, 10, width - 1, 11, lit() ? 0xFFCC443B : 0xFFB98A6A);
        }
    }

    // ---- the rest

    @Override
    public boolean mouseScrolled(double x, double y, double amount) {
        if (page == 1 || fit.toX(x) > 320) return false;
        scroll -= (int) Math.signum(amount);
        rebuildWidgets();
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if ((box == null || !box.isFocused()) && minecraft.options.keyInventory.matches(key, scan)) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    /** What is done in here is answered by the server, which stands still while a single-player world is paused. */
    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
