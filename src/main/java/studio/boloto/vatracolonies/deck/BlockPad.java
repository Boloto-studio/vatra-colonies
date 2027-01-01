package studio.boloto.vatracolonies.deck;

import com.ldtteam.blockui.BOScreen;
import com.ldtteam.blockui.Pane;
import com.ldtteam.blockui.controls.Button;
import com.ldtteam.blockui.controls.TextField;
import com.ldtteam.blockui.views.BOWindow;
import com.ldtteam.blockui.views.DropDownList;
import com.ldtteam.blockui.views.ScrollingView;
import com.ldtteam.blockui.views.View;
import java.lang.reflect.Field;
import java.util.List;
import net.minecraft.client.gui.screens.Screen;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;

/** MineColonies' and Structurize's windows, which are made of other parts than Minecraft's. Only used when BlockUI is there. */
final class BlockPad {
    private static final Field X = field(BOScreen.class, "x"), Y = field(BOScreen.class, "y"), PADDING = field(View.class, "padding");

    private BlockPad() {}

    private static Field field(Class<?> owner, String name) {
        try {
            Field field = owner.getDeclaredField(name);
            field.setAccessible(true);
            return field;
        } catch (NoSuchFieldException e) {
            throw new IllegalStateException(e);
        }
    }

    static boolean is(Screen screen) {
        return screen instanceof BOScreen;
    }

    /** From the window's units to the interface's. */
    private record Place(double x, double y, double scale) {
        static Place of(BOScreen screen) {
            try {
                double gui = screen.getVanillaGuiScale();
                return new Place(X.getDouble(screen) / gui, Y.getDouble(screen) / gui, screen.getRenderScale() / gui);
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(e);
            }
        }

        Target target(Object of, double px, double py, double w, double h) {
            return new Target(of, x + px * scale, y + py * scale, w * scale, h * scale);
        }
    }

    static void add(Screen screen, List<Target> all) {
        BOScreen blocks = (BOScreen) screen;
        BOWindow window = blocks.getWindow();
        walk(Place.of(blocks), window, 0, 0, null, all);
    }

    private static void walk(Place place, View view, double x, double y, double[] clip, List<Target> all) {
        double in = padding(view), left = x + view.getX() + in, top = y + view.getY() + in;
        if (view instanceof ScrollingView) clip = new double[]{y + view.getY(), y + view.getY() + view.getHeight()};
        if (view.getParent() instanceof ScrollingView list && list.getContainer() == view) top -= list.getScrollY();
        for (Pane pane : List.copyOf(view.getChildren())) {
            if (!pane.isVisible()) continue;
            double px = left + pane.getX(), py = top + pane.getY(), middle = py + pane.getHeight() / 2.0;
            if (clip != null && !(pane instanceof View) && (middle < clip[0] || middle > clip[1])) continue;
            if (pane instanceof PadSpots own) own.padSpots((sx, sy, w, h) -> all.add(place.target(new Targets.Spot(sx, sy), px + sx, py + sy, w, h)));
            else if (pane.isEnabled() && (pane instanceof Button || pane instanceof TextField || pane instanceof DropDownList)) all.add(place.target(pane, px, py, pane.getWidth(), pane.getHeight()));
            else if (pane instanceof View inside) walk(place, inside, left, top, clip, all);
        }
    }

    private static double padding(View view) {
        try {
            return PADDING.getInt(view);
        } catch (IllegalAccessException e) {
            return 0;
        }
    }

    static boolean more(Screen screen, Target at, int dy) {
        if (!(at.of() instanceof Pane pane)) return false;
        for (Pane each = pane; each != null; each = each.getParent()) {
            if (!(each instanceof ScrollingView list)) continue;
            double before = list.getScrollY();
            list.setScrollY(before + dy * Math.max(12, pane.getHeight() * 1.5));
            return list.getScrollY() != before;
        }
        return false;
    }

    /** The bumpers: a book's chapters, or the buttons for the next and the last page. */
    /** Whether there are pages to turn. */
    static boolean pages(Screen screen) {
        return pages(((BOScreen) screen).getWindow());
    }

    private static boolean pages(View view) {
        for (Pane pane : view.getChildren()) {
            if (!pane.isVisible()) continue;
            String id = pane.getID() == null ? "" : pane.getID().toLowerCase(java.util.Locale.ROOT);
            if (pane instanceof PadSpots || pane instanceof Button button && button.isEnabled() && (id.startsWith("nextpage") || id.startsWith("prevpage")) || pane instanceof View inside && pages(inside)) return true;
        }
        return false;
    }

    static boolean turn(Screen screen, int by) {
        return turn(((BOScreen) screen).getWindow(), by);
    }

    private static boolean turn(View view, int by) {
        for (Pane pane : List.copyOf(view.getChildren())) {
            if (!pane.isVisible()) continue;
            if (pane instanceof PadSpots own && own.padTurn(by)) return true;
            String id = pane.getID() == null ? "" : pane.getID().toLowerCase(java.util.Locale.ROOT);
            if (pane instanceof Button button && button.isEnabled() && (by > 0 ? id.startsWith("nextpage") || id.equals("next") : id.startsWith("prevpage") || id.startsWith("previouspage") || id.equals("previous") || id.equals("prev"))) {
                button.handleClick(1, 1);
                return true;
            }
            if (pane instanceof View inside && turn(inside, by)) return true;
        }
        return false;
    }

    static boolean typing() {
        return Pane.getFocus() instanceof TextField;
    }

    static boolean text(Object of) {
        return of instanceof TextField;
    }
}
