package studio.boloto.vatracolonies.menus;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import org.jetbrains.annotations.Nullable;
import studio.boloto.vatracolonies.guide.GuideScreen;

/** What the Steam Deck's controls need to know about our own menus. */
public final class MenuPad {
    private MenuPad() {}

    /** Where the menu is on the screen, or null if it uses the interface's own units. */
    @Nullable
    public static Fit fit(Screen screen) {
        return screen instanceof MenuScreen menu ? menu.fit : screen instanceof MainMenu main ? main.fit() : null;
    }

    /** Menus that draw all their buttons themselves, or have a list open above the others. */
    public static boolean onlySpots(Screen screen) {
        return screen instanceof GuideScreen || screen instanceof PauseMenu pause && pause.picking();
    }

    /** Scrolls a list of ours. */
    public static boolean more(Screen screen, int dy) {
        return screen instanceof SettingsMenu settings && settings.step(dy) || screen instanceof DeckButtons list && list.step(dy);
    }

    /** The tabs of a menu: the bookmarks or boards at its side, or else the straps at the top. */
    public static boolean turn(Screen screen, int by, boolean straps) {
        List<Wood> tabs = new ArrayList<>();
        for (int round = 0; round < 2 && tabs.isEmpty(); round++) {
            for (GuiEventListener child : screen.children()) {
                if (child instanceof Wood wood && wood.visible && wood.tab() != null && wood instanceof BookTabs.Strap == (straps || round == 1)) tabs.add(wood);
            }
            if (straps) break;
        }
        int at = -1;
        for (int k = 0; k < tabs.size(); k++) if (Boolean.TRUE.equals(tabs.get(k).tab())) at = k;
        if (tabs.size() < 2) return false;
        tabs.get(Math.floorMod(at + by, tabs.size())).act();
        return true;
    }

    /** Whether a building is being placed with our own window. */
    public static boolean building(@Nullable Screen screen) {
        return screen != null && OtherMods.has("structurize") && Building.is(screen);
    }

    /** Apart, because the window's class needs Structurize. */
    private static final class Building {
        static boolean is(Screen screen) {
            return screen instanceof BuildMenu;
        }
    }

    /** Where to go on after a window changed what is in it, or null for whatever is nearest. */
    @Nullable
    public static Object chosen(Screen screen) {
        return screen instanceof DeckButtons list ? list.chosen() : null;
    }

    /** What most people want when a window opens, or null for the first thing in it. */
    @Nullable
    public static Object start(Screen screen) {
        if (screen instanceof WorldsMenu) for (GuiEventListener child : screen.children()) if (child instanceof TextButton button && button.active && button.getMessage().equals(PauseMenu.text("worlds.play"))) return button;
        return null;
    }

    public static boolean isTab(Object of) {
        return of instanceof Wood wood && wood.tab() != null;
    }

    public static boolean isClose(Object of) {
        return of instanceof Book.Close;
    }

    public static boolean hasTabs(Screen screen) {
        int count = 0;
        for (GuiEventListener child : screen.children()) if (child instanceof Wood wood && wood.visible && wood.tab() != null) count++;
        return count > 1;
    }

    /** Whether a finger has to be passed on as it moves, instead of scrolling: a groove, a map, a figure that turns. */
    public static boolean pulls(Screen screen, double x, double y) {
        Fit fit = fit(screen);
        if (fit == null) return false;
        double mx = fit.toX(x), my = fit.toY(y);
        for (GuiEventListener child : screen.children()) if (child instanceof Slider slider && slider.visible && slider.isMouseOver(mx, my)) return true;
        return screen instanceof SkillBook tree && tree.onMap(mx, my) || screen instanceof Encyclopedia almanac && almanac.onView(x, y);
    }

    /** Moves the knob of one of our sliders. */
    public static boolean slide(Object of, int by) {
        return of instanceof Slider slider && slider.keyPressed(by < 0 ? org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT : org.lwjgl.glfw.GLFW.GLFW_KEY_RIGHT, 0, 0);
    }
}
