package studio.boloto.vatracolonies.deck;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractSelectionList;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import studio.boloto.vatracolonies.guide.Beside;
import studio.boloto.vatracolonies.menus.Fit;
import studio.boloto.vatracolonies.menus.MenuPad;

/** Finds everything in a window that the stick can go to. */
final class Targets {
    private static final boolean BLOCKUI = ModList.get().isLoaded("blockui");
    private static final java.lang.reflect.Field TOP = ObfuscationReflectionHelper.findField(AbstractSelectionList.class, "f_93390_"), // y0
            BOTTOM = ObfuscationReflectionHelper.findField(AbstractSelectionList.class, "f_93391_"), ROW = ObfuscationReflectionHelper.findField(AbstractSelectionList.class, "f_93387_"), // y1, itemHeight
            LEFT = ObfuscationReflectionHelper.findField(AbstractSelectionList.class, "f_93393_"), RIGHT = ObfuscationReflectionHelper.findField(AbstractSelectionList.class, "f_93392_"); // x0, x1

    private Targets() {}

    /** Windows that only say that something is loading. */
    static boolean waiting(Screen screen) {
        return screen.children().isEmpty() && (screen instanceof net.minecraft.client.gui.screens.LevelLoadingScreen || screen instanceof net.minecraft.client.gui.screens.ReceivingLevelScreen
                || screen instanceof net.minecraft.client.gui.screens.ProgressScreen || screen instanceof net.minecraft.client.gui.screens.GenericDirtMessageScreen);
    }

    static boolean blocks(Screen screen) {
        return BLOCKUI && BlockPad.is(screen);
    }

    static List<Target> of(Screen screen) {
        List<Target> all = new ArrayList<>();
        if (screen instanceof AbstractContainerScreen<?> box) {
            for (Slot slot : box.getMenu().slots) if (slot.isActive()) all.add(new Target(slot, box.getGuiLeft() + slot.x, box.getGuiTop() + slot.y, 16, 16));
            Beside.padSpots(screen, all.isEmpty() ? null : (x, y, w, h) -> all.add(new Target(new Spot(x, y), x, y, w, h)));
        }
        if (blocks(screen)) BlockPad.add(screen, all);
        Fit fit = MenuPad.fit(screen);
        if (screen instanceof PadSpots own) own.padSpots((x, y, w, h) -> all.add(fit(fit, new Spot(x, y), x, y, w, h)));
        if (!MenuPad.onlySpots(screen)) widgets(screen.children(), fit, all);
        int width = Minecraft.getInstance().getWindow().getGuiScaledWidth(), height = Minecraft.getInstance().getWindow().getGuiScaledHeight();
        // those that can be brought into sight stay
        if (!(screen instanceof PadSpots)) all.removeIf(each -> each.midX() < 0 || each.midY() < 0 || each.midX() >= width || each.midY() >= height);
        return all;
    }

    /** A place that is drawn by hand has nothing but its corner to know it by. */
    record Spot(float x, float y) {}

    private static Target fit(Fit fit, Object of, double x, double y, double w, double h) {
        return fit == null ? new Target(of, x, y, w, h) : new Target(of, fit.x() + x * fit.scale(), fit.y() + y * fit.scale(), w * fit.scale(), h * fit.scale());
    }

    private static void widgets(List<? extends GuiEventListener> children, Fit fit, List<Target> all) {
        for (GuiEventListener each : children) {
            if (each instanceof AbstractSelectionList<?> list) rows(list, all);
            else if (each instanceof AbstractWidget widget) {
                if (widget.visible && widget.active && widget.getWidth() > 2 && widget.getHeight() > 2) all.add(fit(fit, widget, widget.getX(), widget.getY(), widget.getWidth(), widget.getHeight()));
            } else if (each instanceof ContainerEventHandler more) widgets(more.children(), fit, all);
        }
    }

    private static void rows(AbstractSelectionList<?> list, List<Target> all) {
        try {
            int top = TOP.getInt(list), bottom = BOTTOM.getInt(list), tall = ROW.getInt(list), left = LEFT.getInt(list), right = RIGHT.getInt(list), wide = Math.min(list.getRowWidth(), right - left);
            int from = (left + right - wide) / 2;
            for (int k = 0; k < list.children().size(); k++) {
                double y = top + 4 - list.getScrollAmount() + k * tall;
                if (y + tall / 2.0 < top || y + tall / 2.0 > bottom) continue;
                Object row = list.children().get(k);
                List<Target> inside = new ArrayList<>();
                // rows with buttons in them, such as the list of keys
                if (row instanceof ContainerEventHandler more) widgets(more.children(), null, inside);
                inside.removeIf(each -> each.midY() < y || each.midY() > y + tall);
                if (inside.isEmpty()) {
                    if (!(row instanceof ContainerEventHandler)) all.add(new Target(row, from, y, wide, tall - 2));
                } else all.addAll(inside);
            }
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Scrolls the list a thing is in, if there is more of it. */
    static boolean more(Screen screen, Target at, int dy) {
        if (blocks(screen)) return BlockPad.more(screen, at, dy);
        for (GuiEventListener each : screen.children()) {
            if (!(each instanceof AbstractSelectionList<?> list) || !list.isMouseOver(at.midX(), at.midY())) continue;
            double before = list.getScrollAmount();
            list.setScrollAmount(before + dy * at.h() * 1.5);
            return list.getScrollAmount() != before;
        }
        return MenuPad.more(screen, dy);
    }
}
