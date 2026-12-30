package studio.boloto.vatracolonies.menus;

import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;
import studio.boloto.vatracolonies.party.ClientParty;
import studio.boloto.vatracolonies.party.PartyNews;

/** The party: who is in it, whom to invite, and what they do together. */
public final class PartyBook extends MenuScreen {
    private static final int LEFT = 100, RIGHT = 332, TOP = 70, WIDE = 208, MOST = 5, OTHERS = 5;

    private static boolean quests;
    private String search = "", known = "", sure = "";
    private int scroll;
    private PaperBox box;

    PartyBook(@Nullable Screen before) {
        super(ScreenSwap.Kind.PARTY, PauseMenu.text("party"), before);
        ClientParty.look();
    }

    static Component say(String key, Object... with) {
        return PauseMenu.text("party." + key, with);
    }

    private static PartyNews.State party() {
        return ClientParty.state();
    }

    private static boolean in() {
        return !party().members().isEmpty();
    }

    @Override
    public void tick() {
        if (box != null) box.tick();
        if (minecraft.player.tickCount % 20 == 0) ClientParty.look();
        String now = party().toString();
        if (now.equals(known)) return;
        known = now;
        boolean typing = getFocused() == box;
        rebuildWidgets();
        if (typing && box != null) setFocused(box);
    }

    private void refresh() {
        sure = "";
        rebuildWidgets();
    }

    /** A button that asks once more. */
    private TextButton twice(int x, int y, int w, String key, Runnable action) {
        return new TextButton(x, y, w, say(sure.equals(key) ? "sure" : key), () -> {
            if (sure.equals(key)) {
                sure = "";
                action.run();
            } else sure = key;
            rebuildWidgets();
        });
    }

    @Override
    protected void build() {
        known = party().toString();
        box = null;
        boolean leads = ClientParty.leads();
        if (in()) {
            int k = 0;
            for (PartyNews.Member member : party().members()) {
                int y = TOP + 30 + k++ * 39;
                if (!leads || member.id().equals(ClientParty.me())) continue;
                String key = "remove:" + member.id();
                boolean asked = sure.equals(key);
                addRenderableWidget(new Cross(LEFT + 186, y + 11, asked, () -> {
                    sure = asked ? "" : key;
                    if (asked) ClientParty.act("remove", member.id());
                    rebuildWidgets();
                })).tip(say(asked ? "remove.sure" : "remove", member.name()));
            }
            addRenderableWidget(twice(LEFT, TOP + 226, leads ? 100 : WIDE, "leave", () -> ClientParty.act("leave", ClientParty.me())));
            if (leads) addRenderableWidget(twice(LEFT + 108, TOP + 226, 100, "disband", () -> ClientParty.act("disband", ClientParty.me())).red(true)).tip = say("disband.tip");
            addRenderableWidget(new Choice(RIGHT - 3, TOP + 30, say("invite"), !quests, () -> turn(false)));
            addRenderableWidget(new Choice(RIGHT + font.width(say("invite")) + 8, TOP + 30, say("quests"), quests, () -> turn(true)));
            if (quests) {
                int y = TOP + 54 + height(party().together()) + 20;
                for (PartyNews.Quest quest : party().own()) {
                    if (y > TOP + 210) break;
                    addRenderableWidget(new TextButton(RIGHT + 134, y, 74, say("share"), () -> ClientParty.act("share", quest.id()))).tip(say("share.tip"));
                    y += 24;
                }
                return;
            }
        }
        invite(TOP + (in() ? 50 : 32), leads || !in());
    }

    private void turn(boolean to) {
        quests = to;
        refresh();
    }

    private void invite(int y, boolean may) {
        box = addRenderableWidget(new PaperBox(RIGHT, y, WIDE, say("search"), search));
        box.setResponder(text -> {
            if (text.equals(search)) return;
            search = text;
            scroll = 0;
            rebuildWidgets();
            setFocused(box);
        });
        List<PartyNews.Other> found = found();
        scroll = Math.max(0, Math.min(scroll, found.size() - OTHERS));
        for (int k = 0; k < Math.min(OTHERS, found.size()); k++) {
            PartyNews.Other other = found.get(k + scroll);
            if (other.taken() || other.invited()) continue;
            TextButton button = new TextButton(RIGHT + 138, y + 23 + k * 29, 70, say("invite"), () -> ClientParty.act("invite", other.id()));
            button.active = may && party().members().size() < MOST;
            addRenderableWidget(button.tip(button.active ? null : say(may ? "full" : "leader_only")));
        }
    }

    private List<PartyNews.Other> found() {
        String look = search.toLowerCase(Locale.ROOT).strip();
        return party().others().stream().filter(o -> o.name().toLowerCase(Locale.ROOT).contains(look)).sorted(java.util.Comparator.comparing(PartyNews.Other::taken).thenComparing(o -> !o.near())
                .thenComparing(PartyNews.Other::name)).toList();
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
        head(g, PauseMenu.text("party"), LEFT);
        if (in()) members(g);
        else alone(g);
        if (in() && quests) {
            head(g, say("quests"), RIGHT);
            together(g);
        } else {
            head(g, say(in() ? "invite" : "whom"), RIGHT);
            others(g, TOP + (in() ? 50 : 32));
        }
    }

    private void head(GuiGraphics g, Component title, int x) {
        Book.title(g, title.getString(), x, TOP - 2, WIDE);
        Book.divider(g, x, TOP + 18, WIDE);
    }

    private void alone(GuiGraphics g) {
        int y = Book.words(g, font.split(say("about", MOST), WIDE), LEFT, TOP + 34, Book.INK) + 12;
        Book.line(g, say("does"), LEFT, y, Book.RED);
        y += 14;
        Book.Picture[] icons = {Book.item(Items.GOLDEN_APPLE), Book.item(Items.WRITABLE_BOOK), Book.item(Items.FILLED_MAP)};
        for (int k = 0; k < 3; k++) {
            icons[k].draw(g, LEFT, y);
            y = Math.max(y + 24, Book.words(g, font.split(say("does." + k), WIDE - 24), LEFT + 24, y, Book.INK) + 4);
        }
        Book.words(g, font.split(say("ends"), WIDE), LEFT, y + 12, Book.SOFT);
    }

    private void members(GuiGraphics g) {
        Book.right(g, say("count", party().members().size(), MOST).getString(), LEFT + WIDE, TOP + 4, Book.SOFT);
        for (int k = 0; k < MOST; k++) {
            int y = TOP + 30 + k * 39;
            if (k >= party().members().size()) {
                for (int d = 0; d < WIDE; d += 6) {
                    g.fill(LEFT + d, y, LEFT + Math.min(WIDE, d + 3), y + 1, 0xFFA97A58);
                    g.fill(LEFT + d, y + 35, LEFT + Math.min(WIDE, d + 3), y + 36, 0xFFA97A58);
                }
                for (int d = 0; d < 36; d += 6) {
                    g.fill(LEFT, y + d, LEFT + 1, y + Math.min(36, d + 3), 0xFFA97A58);
                    g.fill(LEFT + WIDE - 1, y + d, LEFT + WIDE, y + Math.min(36, d + 3), 0xFFA97A58);
                }
                String free = say("free").getString();
                Art.text(g, free, LEFT + (WIDE - font.width(free)) / 2, y + 14, Book.SOFT, 0);
                continue;
            }
            PartyNews.Member member = party().members().get(k);
            boolean self = member.id().equals(ClientParty.me());
            g.fill(LEFT, y, LEFT + WIDE, y + 36, 0xFFE8C5A4);
            Book.frame(g, LEFT, y, WIDE, 36, 0xFFC79A78);
            face(g, member.id(), LEFT + 6, y + 6, 24);
            String name = Art.shorten(member.name(), 100);
            Art.text(g, name, LEFT + 38, y + 5, Book.INK, 0);
            if (member.id().equals(party().leader())) Book.line(g, say("leader"), LEFT + 44 + font.width(name), y + 5, Book.RED);
            if (self) Book.right(g, say("you").getString(), LEFT + WIDE - 8, y + 14, Book.SOFT);
            PartyNews.Health health = ClientParty.health(member.id());
            if (!member.online()) Book.line(g, say("away"), LEFT + 38, y + 19, Book.SOFT);
            else {
                bar(g, LEFT + 38, y + 18, health == null ? 0 : health.health(), 0xFFB4332C, 0xFFE58A74);
                bar(g, LEFT + 38, y + 27, health == null ? 0 : health.mana(), 0xFF3B69A8, 0xFF6FA4DC);
            }
        }
    }

    private static void bar(GuiGraphics g, int x, int y, float part, int color, int light) {
        g.fill(x - 1, y - 1, x + 97, y + 7, Art.DARK);
        g.fill(x, y, x + 96, y + 6, Book.INK);
        int to = x + Math.round(part * 96);
        g.fill(x, y, to, y + 6, color);
        g.fill(x, y, to, y + 2, light);
    }

    static void face(GuiGraphics g, UUID id, int x, int y, int size) {
        if (size > 16) {
            g.fill(x - 4, y - 4, x + size + 4, y + size + 4, Art.DARK);
            g.fill(x - 3, y - 3, x + size + 3, y + size + 3, 0xFF845937);
        }
        g.fill(x - 1, y - 1, x + size + 1, y + size + 1, Art.DARK);
        PlayerInfo info = Minecraft.getInstance().getConnection() == null ? null : Minecraft.getInstance().getConnection().getPlayerInfo(id);
        if (info != null) PlayerFaceRenderer.draw(g, info.getSkinLocation(), x, y, size);
        else g.fill(x, y, x + size, y + size, 0xFF7A4F33);
    }

    private void others(GuiGraphics g, int y) {
        List<PartyNews.Other> found = found();
        if (found.isEmpty()) Book.words(g, font.split(say(party().others().isEmpty() ? in() ? "nobody_else" : "nobody" : "not_found"), WIDE), RIGHT, y + 28, Book.SOFT);
        for (int k = 0; k < Math.min(OTHERS, found.size()); k++) {
            PartyNews.Other other = found.get(k + scroll);
            int at = y + 20 + k * 29;
            face(g, other.id(), RIGHT + 6, at + 6, 16);
            Art.text(g, Art.shorten(other.name(), 104), RIGHT + 30, at + 4, Book.INK, 0);
            Book.line(g, say(other.taken() ? "taken" : other.near() ? "near" : "online"), RIGHT + 30, at + 15, Book.SOFT);
            if (other.invited()) Book.right(g, say("invited").getString(), RIGHT + WIDE - 8, at + 10, Book.RED);
            g.fill(RIGHT - 3, at + 28, RIGHT + 211, at + 29, 0xFFE8C5A4);
        }
        if (!in() && !party().others().isEmpty()) Book.words(g, font.split(say("first"), WIDE), RIGHT, TOP + 224, Book.SOFT);
    }

    /** How tall the shared quests are drawn. */
    private int height(List<PartyNews.Quest> all) {
        if (all.isEmpty()) return font.split(say("quests.none"), WIDE).size() * 10 + 4;
        int tall = 14;
        for (PartyNews.Quest quest : all) tall += 28 + quest.goals().size() * 13;
        return tall;
    }

    private void together(GuiGraphics g) {
        int y = TOP + 54;
        List<PartyNews.Quest> all = party().together();
        if (all.isEmpty()) Book.words(g, font.split(say("quests.none"), WIDE), RIGHT, y, Book.SOFT);
        else {
            Book.line(g, say("together"), RIGHT, y, Book.RED);
            int at = y + 14;
            for (PartyNews.Quest quest : all) {
                if (at > TOP + 200) break;
                Book.item(Items.WRITABLE_BOOK).draw(g, RIGHT + 4, at + 3);
                Art.text(g, Art.shorten(quest.title(), WIDE - 28), RIGHT + 26, at + 2, Book.INK, 0);
                if (!quest.by().isEmpty()) Art.text(g, Art.shorten(say("started", quest.by()).getString(), WIDE - 28), RIGHT + 26, at + 13, Book.SOFT, 0);
                at += 26;
                for (PartyNews.Goal goal : quest.goals()) {
                    Book.check(g, RIGHT + 6, at, goal.have() >= goal.need());
                    String count = goal.need() > 1 ? say("of", goal.have(), goal.need()).getString() : "";
                    Art.text(g, Art.shorten(goal.text(), WIDE - 34 - font.width(count)), RIGHT + 22, at + 1, Book.INK, 0);
                    Book.right(g, count, RIGHT + WIDE - 4, at + 1, Book.SOFT);
                    at += 13;
                }
                at += 2;
            }
        }
        y += height(all) + 4;
        if (party().own().isEmpty()) {
            Book.divider(g, RIGHT, y, WIDE);
            Book.words(g, font.split(say("quests.how"), WIDE), RIGHT, y + 16, Book.SOFT);
            return;
        }
        Book.line(g, say("own"), RIGHT, y, Book.RED);
        y += 16;
        for (PartyNews.Quest quest : party().own()) {
            if (y > TOP + 210) break;
            Art.text(g, Art.shorten(quest.title(), 126), RIGHT + 4, y + 6, Book.INK, 0);
            y += 24;
        }
    }

    /** Words to choose between two pages. */
    private static final class Choice extends Wood {
        private final boolean on;

        Choice(int x, int y, Component text, boolean on, Runnable action) {
            super(x, y, Minecraft.getInstance().font.width(text) + 6, 13, text, action);
            this.on = on;
        }

        @Override
        protected boolean lifts() {
            return false;
        }

        @Override
        protected void draw(GuiGraphics g, int mouseX, int mouseY) {
            if (on) {
                g.fill(-1, -1, width + 1, height + 1, Art.DARK);
                g.fill(0, 0, width, height, 0xFF7D0D19);
            }
            Art.text(g, getMessage().getString(), 3, 3, on ? Art.PALE_GOLD : lit() ? Book.RED : Book.SOFT, 0);
        }
    }

    private static final class Cross extends Wood {
        private final boolean asked;

        Cross(int x, int y, boolean asked, Runnable action) {
            super(x, y, 15, 15, Component.literal("x"), action);
            this.asked = asked;
        }

        @Override
        protected void draw(GuiGraphics g, int mouseX, int mouseY) {
            g.fill(0, 0, 15, 15, Art.DARK);
            g.fill(1, 1, 14, 14, asked ? 0xFF93171D : lit() ? 0xFF9B7244 : 0xFF845937);
            g.fill(1, 1, 14, 2, asked ? 0xFFCC443B : 0xFFAD8854);
            g.fill(1, 13, 14, 14, asked ? 0xFF7D0D19 : 0xFF6D4327);
            for (int k = 0; k < 5; k++) {
                g.fill(5 + k, 5 + k, 6 + k, 6 + k, 0xFFFFFFFF);
                g.fill(9 - k, 5 + k, 10 - k, 6 + k, 0xFFFFFFFF);
            }
        }
    }

    @Override
    public boolean mouseScrolled(double x, double y, double amount) {
        if (in() && quests || fit.toX(x) < 320) return false;
        scroll -= (int) Math.signum(amount);
        rebuildWidgets();
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (!(getFocused() instanceof PaperBox) && minecraft.options.keyInventory.matches(key, scan)) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    /** The server answers what is done in here. */
    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
