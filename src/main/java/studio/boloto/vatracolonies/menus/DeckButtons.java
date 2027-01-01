package studio.boloto.vatracolonies.menus;

import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;
import studio.boloto.vatracolonies.deck.Bindings;
import studio.boloto.vatracolonies.deck.Deck;
import studio.boloto.vatracolonies.deck.DeckGlyphs;
import studio.boloto.vatracolonies.deck.PadButton;

/** Which of the Steam Deck's buttons does what: one board for walking, riding and flying each. Picking a button opens the list of everything it can do. */
final class DeckButtons extends MenuScreen {
    private static final PadButton[] LEFT = {PadButton.L2, PadButton.L1, PadButton.VIEW, PadButton.UP, PadButton.DOWN, PadButton.LEFT, PadButton.RIGHT, PadButton.L3, PadButton.LPAD, PadButton.L4, PadButton.L5},
            RIGHT = {PadButton.R2, PadButton.R1, PadButton.MENU, PadButton.Y, PadButton.X, PadButton.B, PadButton.A, PadButton.R3, PadButton.RPAD, PadButton.R4, PadButton.R5};
    private static final int ROWS = 12, TOP = 78, TALL = 18, WIDE = 262;

    private Bindings.When when = Bindings.When.FOOT;
    @Nullable
    private PadButton picking, last;
    private List<String> choices = List.of();
    private int first;

    DeckButtons(@Nullable Screen before) {
        super(ScreenSwap.Kind.SETTINGS, SettingsMenu.text("deck.buttons"), before);
    }

    @Override
    protected void build() {
        int k = 0;
        for (Bindings.When each : Bindings.When.values()) {
            addRenderableWidget(new TextButton(140 + 122 * k++, 48, 116, SettingsMenu.text("deck.when." + each.name().toLowerCase(java.util.Locale.ROOT)), () -> {
                when = each;
                picking = null;
                rebuildWidgets();
            }) {
                @Override
                Boolean tab() {
                    return when == each;
                }
            }.red(when == each));
        }
        if (picking == null) {
            for (int row = 0; row < LEFT.length; row++) {
                addRenderableWidget(new Line(50, TOP + row * TALL, LEFT[row]));
                addRenderableWidget(new Line(328, TOP + row * TALL, RIGHT[row]));
            }
            TextButton usual = new TextButton(50, 287, 150, SettingsMenu.text("deck.usual"), () -> {
                Bindings.reset();
                rebuildWidgets();
            });
            usual.active = Bindings.changed();
            addRenderableWidget(usual);
        } else for (int row = 0; row < ROWS && first + row < choices.size(); row++) addRenderableWidget(new Choice(150, TOP + row * 17, choices.get(first + row)));
        addRenderableWidget(new TextButton(476, 287, 114, SettingsMenu.text("done"), this::onClose).red(true));
    }

    @Override
    protected void behind(GuiGraphics g) {
        if (minecraft.level != null) g.fill(0, 0, width, height, 0xA0140A05);
        else renderDirtBackground(g);
    }

    @Override
    protected void below(GuiGraphics g, int mouseX, int mouseY) {
        for (int x : new int[]{120, 517}) Art.rope(g, x, Math.min(-10, fit.top()) - 340, 40);
        Art.panel(g, Art.WOOD, 36, 34, 568, 292);
        TextButton.board(g, 205, 19, 230);
        Art.centered(g, getTitle().getString(), 320, 25, Art.PALE_GOLD, 0xFF3A2A20);
        Art.panel(g, Art.PAPER, 42, 71, 556, 213);
        if (picking == null) return;
        DeckGlyphs.draw(g, picking, 96, TOP + 4);
        if (choices.size() > ROWS) {
            int h = ROWS * 17, bar = Math.max(14, h * ROWS / choices.size()), at = (h - bar) * first / (choices.size() - ROWS);
            g.fill(496, TOP, 499, TOP + h, Art.SAND);
            g.fill(496, TOP + at, 499, TOP + at + bar, 0xFF845937);
        }
    }

    @Nullable
    Object chosen() {
        for (var child : children()) if (child instanceof Choice choice && choice.on || child instanceof Line line && line.button == last) return child;
        return null;
    }

    boolean step(int by) {
        if (picking == null) return false;
        int next = Math.max(0, Math.min(choices.size() - ROWS, first + by));
        if (next == first) return false;
        first = next;
        rebuildWidgets();
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double amount) {
        return step(-3 * (int) Math.signum(amount));
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (picking != null && key == GLFW.GLFW_KEY_ESCAPE) {
            picking = null;
            rebuildWidgets();
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    /** One button and what it does. It lights up while the real one is pressed. */
    private final class Line extends Wood {
        private final PadButton button;
        private final String action;
        private final boolean own;

        Line(int x, int y, PadButton button) {
            super(x, y, WIDE, TALL - 1, Component.empty(), () -> {
                picking = last = button;
                choices = Bindings.choices();
                first = Math.max(0, Math.min(choices.size() - ROWS, choices.indexOf(Bindings.action(when, button)) - 3));
                rebuildWidgets();
            });
            this.button = button;
            action = Bindings.action(when, button);
            own = when == Bindings.When.FOOT || Bindings.own(when, button);
            setMessage(Bindings.name(action));
        }

        @Override
        protected boolean lifts() {
            return false;
        }

        @Override
        protected void draw(GuiGraphics g, int mouseX, int mouseY) {
            boolean down = Deck.pressed(button) && !lit();
            if (lit() || down) g.fill(0, 0, width, height, down ? 0xFFE0AC48 : 0xFFFFE9D6);
            g.fill(0, height, width, height + 1, Art.SAND);
            DeckGlyphs.draw(g, button, 4 + (17 - DeckGlyphs.width(button)) / 2, 2);
            Art.text(g, Art.shorten(getMessage().getString(), width - 34), 28, 5, own ? Art.INK : 0xFF936946, 0);
        }
    }

    private final class Choice extends Wood {
        private final boolean on;

        Choice(int x, int y, String action) {
            super(x, y, 340, 16, Bindings.name(action), () -> {
                Bindings.change(when, picking, action);
                picking = null;
                rebuildWidgets();
            });
            on = action.equals(Bindings.action(when, picking));
        }

        @Override
        protected boolean lifts() {
            return false;
        }

        @Override
        protected void draw(GuiGraphics g, int mouseX, int mouseY) {
            if (on || lit()) g.fill(0, 0, width, height, lit() ? 0xFFFFE9D6 : 0xFFF3C9A6);
            g.fill(0, height, width, height + 1, Art.SAND);
            Art.text(g, Art.shorten(getMessage().getString(), width - 12), 6, 4, on ? Art.WAX : Art.INK, 0);
        }
    }
}
