package studio.boloto.vatracolonies.menus;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;
import studio.boloto.vatracolonies.menu.MenuScene;

/** The settings: a wooden board with seven tabs and a page. What is on the pages is in {@link SettingsPages}. */
final class SettingsMenu extends MenuScreen {
    static final int PAGE_X = 194, PAGE_Y = 62;
    private static final int PAGE_END = PAGE_Y + 215;

    /** The tabs, by the names of their icons. */
    enum Tab {VIDEO, SOUND, KEYS, CAMERA, SCREEN, LANG, EYE, /** Only on a Steam Deck. */ DECK}

    /**
     * One thing on a page.
     *
     * @param name     empty for things that aren't rows, such as the cards
     * @param controls placed with their y counted from the top of the line
     */
    record Line(int height, @Nullable Component name, @Nullable Component tip, List<Wood> controls, int[] tops) {
        Line(int height, @Nullable Component name, @Nullable Component tip, List<Wood> controls) {
            this(height, name, tip, controls, controls.stream().mapToInt(Wood::getY).toArray());
            if (name != null) controls.forEach(control -> control.setting = name);
        }
    }

    private final List<TabButton> tabs = new ArrayList<>();
    private List<Line> lines = List.of();
    private Tab tab = Tab.VIDEO;
    private int first;
    private long turned = born + 200;

    SettingsMenu(@Nullable Screen before) {
        super(ScreenSwap.Kind.SETTINGS, PauseMenu.text("settings"), before);
    }

    /** Opens on another page than the first. */
    SettingsMenu at(Tab tab) {
        this.tab = tab;
        return this;
    }

    static Component text(String key, Object... with) {
        return Component.translatable("vatracolonies.settings." + key, with);
    }

    // ---- building

    @Override
    protected void build() {
        tabs.clear();
        for (Tab each : Tab.values()) if (each != Tab.DECK || studio.boloto.vatracolonies.deck.DeckHere.YES) tabs.add(addRenderableWidget(new TabButton(each)));
        lines = new SettingsPages(this).lines(tab);
        for (Line line : lines) line.controls.forEach(this::addRenderableWidget);
        addRenderableWidget(new TextButton(472, 287, 114, text("done"), this::onClose).red(true));
        first = Math.min(first, last());
        place();
    }

    /** Shows the page again with everything as it is now. */
    void refresh() {
        int focus = children().indexOf(getFocused());
        rebuildWidgets();
        if (focus >= 0 && focus < children().size()) setFocused(children().get(focus));
    }

    private void open(Tab next) {
        tab = next;
        first = 0;
        turned = Motion.now();
        rebuildWidgets();
        setFocused(tabs.get(next.ordinal()));
    }

    /** The furthest the page can be scrolled: the first line at the top while the last one is still in sight. */
    private int last() {
        int room = PAGE_END - PAGE_Y, k = lines.size();
        while (k > 0 && room >= lines.get(k - 1).height) room -= lines.get(--k).height;
        return k;
    }

    private void scroll(int by) {
        int next = Math.max(0, Math.min(last(), first + by));
        if (next == first) return;
        first = next;
        place();
    }

    /** @return whether there was more to show */
    boolean step(int by) {
        int before = first;
        scroll(by);
        return first != before;
    }

    /** Puts the lines that fit where they belong and hides the others. Lines never show up cut in half. */
    private void place() {
        int y = PAGE_Y;
        for (int i = 0; i < lines.size(); i++) {
            Line line = lines.get(i);
            boolean shown = i >= first && y + line.height <= PAGE_END;
            for (int k = 0; k < line.controls.size(); k++) {
                Wood control = line.controls.get(k);
                control.visible = shown;
                control.setY(y + line.tops[k]);
            }
            if (i >= first) y = shown ? y + line.height : PAGE_END + 1;
        }
    }

    // ---- drawing

    @Override
    protected float dropped() {
        return Art.snap(-340 * (1 - Motion.settle(Motion.part(born, 0, 420))));
    }

    @Override
    protected void behind(GuiGraphics g) {
        if (minecraft.level != null) {
            g.fill(0, 0, width, height, 0xA0140A05);
            return;
        }
        MenuScene.closer();
        if (!MenuScene.drawBehind(this, g)) renderDirtBackground(g);
    }

    private float comes(int row) {
        return (float) Math.ceil(Motion.part(turned, row * 28, 220) * 5) / 5;
    }

    @Override
    protected void below(GuiGraphics g, int mouseX, int mouseY) {
        for (int x : new int[]{120, 517}) Art.rope(g, x, Math.min(-10, fit.top()) - 340, 40);
        Art.panel(g, Art.WOOD, 36, 34, 568, 292);
        TextButton.board(g, 245, 19, 150);
        Art.centered(g, getTitle().getString(), 320, 25, Art.PALE_GOLD, 0xFF3A2A20);
        Art.panel(g, Art.PAPER, 182, 50, 406, 232);

        Component tip = null;
        int y = PAGE_Y;
        for (int i = first, row = 0; i < lines.size() && y + lines.get(i).height <= PAGE_END; y += lines.get(i++).height, row++) {
            Line line = lines.get(i);
            boolean over = mouseX >= PAGE_X && mouseX < PAGE_X + 382 && mouseY >= y && mouseY < y + line.height;
            float in = 18 * (1 - comes(row));
            for (Wood control : line.controls) {
                control.shiftX = in;
                if (control.lit() && control.tip != null) tip = control.tip;
                else if (over || control.lit()) tip = line.tip != null ? line.tip : tip;
            }
            if (line.name == null) continue;
            g.pose().pushPose();
            g.pose().translate(in, 0, 0);
            if (over) g.fill(PAGE_X + 2, y + 1, PAGE_X + 380, y + 24, 0xFFFFE9D6);
            g.fill(PAGE_X + 2, y + 24, PAGE_X + 380, y + 25, Art.SAND);
            int room = line.controls.stream().mapToInt(Wood::getX).min().orElse(PAGE_X + 370) - PAGE_X - 10;
            Art.text(g, Art.shorten(line.name.getString(), room), PAGE_X + 6, y + 8, Art.INK, 0);
            g.pose().popPose();
        }
        if (last() > 0) {
            int h = 208, bar = Math.max(20, h * (lines.size() - last()) / lines.size()), at = (h - bar) * first / last();
            g.fill(PAGE_X + 383, PAGE_Y, PAGE_X + 386, PAGE_Y + h, Art.SAND);
            g.fill(PAGE_X + 383, PAGE_Y + at, PAGE_X + 386, PAGE_Y + at + bar, 0xFF845937);
        }

        g.fill(52, 286, 462, 308, 0xFF845937);
        g.fill(53, 287, 461, 307, Art.DARK);
        List<FormattedCharSequence> said = font.split(tip != null ? tip : text(tab == Tab.LANG ? "lang.tip" : "tip"), 394);
        for (int i = 0; i < Math.min(2, said.size()); i++) Art.text(g, said.get(i), 60, (said.size() == 1 ? 293 : 288) + i * 9, Art.SAND, 0);
    }

    // The buttons' tips are in the bar at the bottom, so none are shown next to the mouse.
    @Override
    protected boolean tipsAtMouse() {
        return false;
    }

    // ---- mouse and keys

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        boolean used = super.mouseReleased(x, y, button);
        for (Line line : List.copyOf(lines)) for (Wood control : line.controls) if (control instanceof Slider slider) slider.finish();
        return used;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double amount) {
        scroll(-(int) Math.signum(amount));
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (key == GLFW.GLFW_KEY_PAGE_DOWN || key == GLFW.GLFW_KEY_PAGE_UP) {
            scroll(key == GLFW.GLFW_KEY_PAGE_DOWN ? 5 : -5);
            return true;
        }
        // with the arrow keys and Tab the page follows
        boolean down = key == GLFW.GLFW_KEY_DOWN || key == GLFW.GLFW_KEY_TAB && !hasShiftDown(), up = key == GLFW.GLFW_KEY_UP || key == GLFW.GLFW_KEY_TAB && hasShiftDown();
        if (down || up) {
            int at = lineOf(getFocused()), next = at + (down ? 1 : -1);
            if (at >= 0 && next >= 0 && next < lines.size() && !lines.get(next).controls.isEmpty() && !lines.get(next).controls.get(0).visible) {
                while (!lines.get(next).controls.get(0).visible) {
                    int before = first;
                    scroll(down ? 1 : -1);
                    if (first == before) break;
                }
            }
        }
        return super.keyPressed(key, scan, modifiers);
    }

    private int lineOf(@Nullable GuiEventListener control) {
        for (int i = 0; i < lines.size(); i++) if (control instanceof Wood wood && lines.get(i).controls.contains(wood)) return i;
        return -1;
    }

    @Override
    public void removed() {
        minecraft.options.save();
    }

    private final class TabButton extends Wood {
        private final Tab opens;

        TabButton(Tab opens) {
            super(52, 52 + opens.ordinal() * 29, 122, 25, text("tab." + opens.name().toLowerCase(java.util.Locale.ROOT)), () -> open(opens));
            this.opens = opens;
        }

        @Override
        Boolean tab() {
            return tab == opens;
        }

        @Override
        protected boolean lifts() {
            return false;
        }

        @Override
        protected void draw(GuiGraphics g, int mouseX, int mouseY) {
            boolean on = tab == opens;
            int w = on ? 132 : 122;
            g.fill(-1, -1, w + 1, 26, 0xFF1C0400);
            g.fill(0, 0, w, 25, on ? 0xFF7A4F33 : lit() ? 0xFF683F23 : 0xFF45230F);
            g.fill(0, 0, w, 1, 0xFF7A4F33);
            g.fill(0, 23, w, 25, Art.DARK);
            for (int x = 3; x < w - 3; x += 4) {
                g.fill(x, 3, Math.min(x + 2, w - 3), 4, 0x8C936946);
                g.fill(x, 20, Math.min(x + 2, w - 3), 21, 0x8C936946);
            }
            for (int y = 4; y < 20; y += 4) {
                g.fill(3, y, 4, y + 2, 0x8C936946);
                g.fill(w - 4, y, w - 3, y + 2, 0x8C936946);
            }
            Art.picture(g, Art.icon(opens.name().toLowerCase(java.util.Locale.ROOT)), 7, 4, 16, 16);
            Art.text(g, Art.shorten(getMessage().getString(), 90), 28, 8, on ? 0xFFFFFFFF : lit() ? Art.PALE_GOLD : Art.SAND, 0);
        }
    }
}
