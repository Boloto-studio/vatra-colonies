package studio.boloto.vatracolonies.deck;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen;
import net.minecraft.client.gui.screens.inventory.BookEditScreen;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;
import studio.boloto.vatracolonies.guide.Beside;
import studio.boloto.vatracolonies.guide.GuideScreen;
import studio.boloto.vatracolonies.menus.Art;

/** Letters on the screen, for names, searches and the chat. Opens by itself when something to write in is chosen; every key types into the window as usual. */
final class DeckKeyboard {
    private static final String[][] PAGES = {
            {"1234567890", "qwertyuiop", "asdfghjkl'", "zxcvbnm,.?"},
            {"1234567890", "\u0439\u0446\u0443\u043a\u0435\u043d\u0433\u0448\u0449\u0437\u0445\u0457", "\u0444\u0456\u0432\u0430\u043f\u0440\u043e\u043b\u0434\u0436\u0454\u0491", "\u044f\u0447\u0441\u043c\u0438\u0442\u044c\u0431\u044e.,?'"},
            {"1234567890", "!@#$%^&*()", "-_=+[]{}<>", "/\\|~`:;\"',."}};
    private static final int KEY_H = 19;

    private record Key(String face, float x, int y, float w, Runnable act) {}

    private static boolean open, big, top;
    private static int page, row, column;
    private static List<List<Key>> rows = List.of();
    private static int left, up, tall;
    @Nullable
    private static Object chosen;
    private static int wayX, wayY;
    private static long nextStep;

    private DeckKeyboard() {}

    static boolean open() {
        return open;
    }

    /** Whether it is at the top, because what is being written is at the bottom. */
    static boolean top() {
        return open && top;
    }

    static int end() {
        return up + tall + 3;
    }

    static void close() {
        open = false;
        chosen = null;
    }

    /** What is about to be pressed: only things to write in matter. */
    static void wanted(Object of) {
        chosen = of;
    }

    /** Windows that are there to be written in. */
    static void offer(Screen screen) {
        if (screen instanceof ChatScreen || screen instanceof AbstractSignEditScreen || screen instanceof BookEditScreen) show(screen);
    }

    /** After a press: if something to write in was pressed, the letters come up. */
    static void offerTyping(Screen screen) {
        if (Minecraft.getInstance().screen != screen) return;
        if (typing(screen)) show(screen);
        else close();
    }

    private static boolean typing(Screen screen) {
        if (screen instanceof ChatScreen || screen instanceof AbstractSignEditScreen || screen instanceof BookEditScreen) return true;
        if (Targets.blocks(screen) && BlockPad.typing() || Beside.typing(screen) || screen instanceof GuideScreen guide && guide.typing()) return true;
        GuiEventListener focus = screen.getFocused();
        while (focus instanceof ContainerEventHandler more && more.getFocused() != null) focus = more.getFocused();
        return focus instanceof EditBox box && box.isVisible() && box.canConsumeInput() && box.isMouseOver(boxX(screen), boxY(screen));
    }

    private static double boxX(Screen screen) {
        var fit = studio.boloto.vatracolonies.menus.MenuPad.fit(screen);
        return fit == null ? VirtualMouse.x() : fit.toX(VirtualMouse.x());
    }

    private static double boxY(Screen screen) {
        var fit = studio.boloto.vatracolonies.menus.MenuPad.fit(screen);
        return fit == null ? VirtualMouse.y() : fit.toY(VirtualMouse.y());
    }

    private static void show(Screen screen) {
        int height = Minecraft.getInstance().getWindow().getGuiScaledHeight();
        // where it doesn't cover what is being written
        top = screen instanceof ChatScreen || !(screen instanceof AbstractSignEditScreen) && VirtualMouse.y() > height * .5;
        open = true;
        big = false;
        row = 2;
        column = 4;
        wayX = wayY = 0;
        layout();
    }

    private static void layout() {
        int width = Minecraft.getInstance().getWindow().getGuiScaledWidth(), height = Minecraft.getInstance().getWindow().getGuiScaledHeight(), wide = Math.min(430, width - 12);
        tall = 5 * (KEY_H + 2) + 10;
        left = (width - wide) / 2;
        up = top ? 4 : height - tall - 20;
        List<List<Key>> all = new ArrayList<>();
        int y = up + 6;
        for (String line : PAGES[page]) {
            List<Key> keys = new ArrayList<>();
            float w = (wide - 12F) / line.length();
            for (int k = 0; k < line.length(); k++) {
                String letter = line.substring(k, k + 1), face = big ? letter.toUpperCase(java.util.Locale.ROOT) : letter;
                keys.add(new Key(face, left + 6 + k * w, y, w - 2, () -> {
                    VirtualKeys.type(face);
                    if (big) {
                        big = false;
                        layout();
                    }
                }));
            }
            all.add(keys);
            y += KEY_H + 2;
        }
        float unit = (wide - 12F) / 12;
        List<Key> last = new ArrayList<>();
        last.add(new Key(PadButton.L1.glyph() + " Aa", left + 6, y, unit * 2 - 2, DeckKeyboard::bigger));
        last.add(new Key(PadButton.R1.glyph() + (page == 0 ? " \u0423\u043a\u0440" : page == 1 ? " #+=" : " Eng"), left + 6 + unit * 2, y, unit * 2 - 2, DeckKeyboard::other));
        last.add(new Key(PadButton.Y.glyph(), left + 6 + unit * 4, y, unit * 4 - 2, () -> VirtualKeys.type(" ")));
        last.add(new Key(PadButton.X.glyph() + " \u2190", left + 6 + unit * 8, y, unit * 2 - 2, () -> VirtualKeys.key(GLFW.GLFW_KEY_BACKSPACE)));
        last.add(new Key(PadButton.MENU.glyph() + " OK", left + 6 + unit * 10, y, unit * 2 - 2, DeckKeyboard::done));
        all.add(last);
        rows = all;
        row = Math.min(row, rows.size() - 1);
        column = Math.min(column, rows.get(row).size() - 1);
    }

    private static void bigger() {
        big = !big;
        layout();
    }

    private static void other() {
        page = (page + 1) % PAGES.length;
        layout();
    }

    private static void done() {
        Screen screen = Minecraft.getInstance().screen;
        close();
        if (!(screen instanceof BookEditScreen) && !(screen instanceof AbstractSignEditScreen)) VirtualKeys.key(GLFW.GLFW_KEY_ENTER);
        else if (screen instanceof AbstractSignEditScreen) VirtualKeys.key(GLFW.GLFW_KEY_ESCAPE);
    }

    static void frame(PadReader.State pad, float[] stick, long down, long time) {
        long all = pad.buttons();
        int dx = (all & PadButton.LEFT.mask()) != 0 ? -1 : (all & PadButton.RIGHT.mask()) != 0 ? 1 : 0, dy = (all & PadButton.UP.mask()) != 0 ? -1 : (all & PadButton.DOWN.mask()) != 0 ? 1 : 0;
        if (dx == 0 && dy == 0 && stick[2] > .5F) {
            if (Math.abs(stick[0]) > Math.abs(stick[1])) dx = stick[0] < 0 ? -1 : 1;
            else dy = stick[1] > 0 ? -1 : 1;
        }
        if (dx != wayX || dy != wayY || (dx != 0 || dy != 0) && time > nextStep) {
            nextStep = time + (dx != wayX || dy != wayY ? 300_000_000L : 85_000_000L);
            wayX = dx;
            wayY = dy;
            walk(dx, dy);
        }
        for (PadButton each : PadButton.REAL) {
            if ((down & each.mask()) == 0) continue;
            switch (each) {
                case A, RPAD -> rows.get(row).get(column).act.run();
                case X -> VirtualKeys.key(GLFW.GLFW_KEY_BACKSPACE);
                case Y -> VirtualKeys.type(" ");
                case L1 -> bigger();
                case R1 -> other();
                case MENU -> done();
                case B -> {
                    boolean only = Minecraft.getInstance().screen instanceof ChatScreen;
                    close();
                    if (only) VirtualKeys.key(GLFW.GLFW_KEY_ESCAPE); // there is nothing else in it
                }
                default -> {}
            }
            if (!open) return;
        }
    }

    private static void walk(int dx, int dy) {
        if (dx == 0 && dy == 0) return;
        Key now = rows.get(row).get(column);
        if (dy != 0) {
            row = Math.floorMod(row + dy, rows.size());
            float middle = now.x + now.w / 2;
            List<Key> keys = rows.get(row);
            column = 0;
            for (int k = 1; k < keys.size(); k++) if (Math.abs(keys.get(k).x + keys.get(k).w / 2 - middle) < Math.abs(keys.get(column).x + keys.get(column).w / 2 - middle)) column = k;
        } else column = Math.floorMod(column + dx, rows.get(row).size());
    }

    /** @return whether the finger was on the keyboard */
    static boolean touch(double x, double y) {
        for (int r = 0; r < rows.size(); r++) for (int k = 0; k < rows.get(r).size(); k++) {
            Key key = rows.get(r).get(k);
            if (x < key.x - 1 || y < key.y - 1 || x >= key.x + key.w + 1 || y >= key.y + KEY_H + 1) continue;
            row = r;
            column = k;
            key.act.run();
            return true;
        }
        return x >= left && y >= up && y < up + tall && x < Minecraft.getInstance().getWindow().getGuiScaledWidth() - left;
    }

    static List<Object[]> hints() {
        return List.of(new Object[]{PadButton.A, "type"}, new Object[]{PadButton.X, "erase"}, new Object[]{PadButton.Y, "space"}, new Object[]{PadButton.MENU, "done"}, new Object[]{PadButton.B, "back"});
    }

    static void draw(GuiGraphics g) {
        if (!open) return;
        int wide = Minecraft.getInstance().getWindow().getGuiScaledWidth() - 2 * left;
        g.pose().pushPose();
        g.pose().translate(0, 0, 700);
        Art.panel(g, Art.WOOD, left, up, wide, tall);
        for (int r = 0; r < rows.size(); r++) for (int k = 0; k < rows.get(r).size(); k++) {
            Key key = rows.get(r).get(k);
            boolean on = r == row && k == column;
            int x0 = Math.round(key.x), x1 = Math.round(key.x + key.w), y = key.y;
            g.fill(x0, y, x1, y + KEY_H, on ? Art.GOLD : Art.DARK);
            g.fill(x0 + 1, y + 1, x1 - 1, y + KEY_H - 1, on ? 0xFF93171D : 0xFFF0CAB0);
            g.fill(x0 + 1, y + KEY_H - 3, x1 - 1, y + KEY_H - 1, on ? 0xFF7D0D19 : 0xFFCFA186);
            Art.centered(g, key.face, (x0 + x1 + 1) / 2F, y + 5, on ? 0xFFFFFFFF : Art.INK, 0);
        }
        g.pose().popPose();
    }
}
