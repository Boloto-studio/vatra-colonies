package studio.boloto.vatracolonies.deck;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraftforge.client.gui.CreativeTabsScreenPage;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;
import studio.boloto.vatracolonies.menus.MenuPad;

/**
 * The Deck's buttons in windows. The stick and the cross walk from one thing to the next by putting the game's own mouse on it, so every window
 * lights up and explains what it always does. The right trackpad moves a free pointer, for everything that can't be walked to.
 */
final class ScreenPad {
    private static final long FIRST = 330_000_000L, AGAIN = 95_000_000L;

    @Nullable
    private static Screen screen;
    private static List<Target> targets = List.of();
    @Nullable
    private static Target at;
    /** Whether the pointer is free instead of sitting on something. */
    private static boolean free, freeWanted, empty;
    /** Whether the stick was used since the window opened. */
    private static boolean walked;
    private static boolean carried, padWas;
    private static int wayX, wayY;
    private static long nextStep;
    private static double rolled, padX, padY;
    private static long movedAt;

    private ScreenPad() {}

    /** What is lit up, or null. */
    @Nullable
    static Target at() {
        return free ? null : at;
    }

    static boolean free() {
        return free;
    }

    private static void opened(Screen now) {
        screen = now;
        at = null;
        freeWanted = walked = false;
        wayX = wayY = 0;
        rolled = 0;
        movedAt = 0;
        DeckKeyboard.close();
        targets = Targets.of(now);
        empty = targets.isEmpty();
        free = pointerOnly(now) || empty;
        if (free) VirtualMouse.move(Minecraft.getInstance().getWindow().getGuiScaledWidth() / 2.0, Minecraft.getInstance().getWindow().getGuiScaledHeight() / 2.0);
        else if (!BuildPad.world(now)) go(first(now));
        DeckKeyboard.offer(now);
    }

    /** The maps are looked at, not walked through. */
    static boolean pointerOnly(Screen screen) {
        return screen.getClass().getName().startsWith("xaero.map.gui.GuiMap");
    }

    private static Target first(Screen now) {
        if (now instanceof AbstractContainerScreen<?>) {
            for (Target each : targets) if (each.of() instanceof Slot slot && (now instanceof InventoryScreen ? slot.index == 9 : !(slot.container instanceof Inventory))) return each;
        }
        if (Targets.blocks(now)) { // the one at the top left, not the cross that closes it
            Target best = targets.get(0);
            for (Target each : targets) if (each.y() + each.x() * .5 < best.y() + best.x() * .5) best = each;
            return best;
        }
        Object start = MenuPad.start(now);
        if (start != null) for (Target each : targets) if (each.of() == start) return each;
        // not a tab: those have their own buttons
        for (Target each : targets) if (!MenuPad.isTab(each.of()) && !MenuPad.isClose(each.of()) && !(each.of() instanceof EditBox)) return each;
        return targets.get(0);
    }

    /** A finger or a mouse was used: the next step starts from there. */
    static void forget() {
        at = null;
    }

    /** From the free pointer back to the buttons. */
    static void walk(Screen now) {
        targets = Targets.of(now);
        if (!targets.isEmpty()) go(first(now));
    }

    static void frame(Screen now, PadReader.State pad, float[] left, float[] right, long down, long up, long all, float passed, long time) {
        if (now != screen) opened(now);
        if (DeckKeyboard.open()) {
            DeckKeyboard.frame(pad, left, down, time);
            return;
        }
        if (BuildPad.frame(now, pad, left, right, down, all, passed)) return;
        targets = Targets.of(now);
        if (empty && !targets.isEmpty()) { // its buttons only woke up now
            empty = false;
            if (free && !freeWanted && !pointerOnly(now)) go(first(now));
        }
        follow();

        // ---- walking
        boolean canWalk = !targets.isEmpty() && !pointerOnly(now);
        int dx = 0, dy = 0;
        if ((all & PadButton.LEFT.mask()) != 0) dx = -1;
        else if ((all & PadButton.RIGHT.mask()) != 0) dx = 1;
        else if ((all & PadButton.UP.mask()) != 0) dy = -1;
        else if ((all & PadButton.DOWN.mask()) != 0) dy = 1;
        else if (left[2] > .5F && !freeWanted && canWalk) {
            if (Math.abs(left[0]) > Math.abs(left[1])) dx = left[0] < 0 ? -1 : 1;
            else dy = left[1] > 0 ? -1 : 1;
        }
        long cross = down & (PadButton.LEFT.mask() | PadButton.RIGHT.mask() | PadButton.UP.mask() | PadButton.DOWN.mask());
        if (cross != 0) { // also when it was let go and pressed again between two pictures
            if (dx == 0 && dy == 0) {
                dx = (cross & PadButton.LEFT.mask()) != 0 ? -1 : (cross & PadButton.RIGHT.mask()) != 0 ? 1 : 0;
                dy = dx != 0 ? 0 : (cross & PadButton.UP.mask()) != 0 ? -1 : 1;
            }
            wayX = wayY = 2;
        }
        if (dx != wayX || dy != wayY) {
            wayX = dx;
            wayY = dy;
            nextStep = time + FIRST;
            if (dx != 0 || dy != 0) step(now, dx, dy);
        } else if ((dx != 0 || dy != 0) && time > nextStep) {
            nextStep = time + AGAIN;
            step(now, dx, dy);
        }

        // ---- the free pointer
        if (pointerOnly(now) && left[2] > 0) MapPull.pull(left, passed);
        else {
            MapPull.stop();
            if (left[2] > 0 && (freeWanted || !canWalk)) point(left[0] * left[2] * 330 * passed, -left[1] * left[2] * 330 * passed);
        }
        if (pad.sensor(PadButton.RPAD_TOUCH)) {
            if (padWas) point((pad.rpx() - padX) * 190, -(pad.rpy() - padY) * 120);
            padX = pad.rpx();
            padY = pad.rpy();
        }
        padWas = pad.sensor(PadButton.RPAD_TOUCH);
        if ((down & PadButton.L3.mask()) != 0) {
            freeWanted = free = !free;
            if (!free) step(now, 0, 0);
        }

        // ---- scrolling
        double roll = Math.abs(right[1]) > .15F ? right[1] * right[2] * 14 * passed : 0;
        if ((all & PadButton.L2.mask()) != 0) roll += 16 * passed * pad.l2();
        if ((all & PadButton.R2.mask()) != 0) roll -= 16 * passed * pad.r2();
        if (roll == 0) rolled = 0;
        else {
            if (rolled == 0) rolled = Math.signum(roll); // at once, then steadily
            rolled += roll;
            while (Math.abs(rolled) >= 1) {
                VirtualMouse.scroll(Math.signum(rolled));
                rolled -= Math.signum(rolled);
            }
            if (rolled == 0) rolled = Math.signum(roll) * 1E-6;
        }

        // ---- buttons
        press(now, down, up);
    }

    private static void press(Screen now, long down, long up) {
        if ((up & (PadButton.A.mask() | PadButton.X.mask() | PadButton.RPAD.mask())) != 0) VirtualMouse.release();
        for (PadButton each : PadButton.REAL) {
            if ((down & each.mask()) == 0) continue;
            switch (each) {
                case A, RPAD -> {
                    if (at != null && !free) {
                        DeckKeyboard.wanted(at.of());
                        if (at.of() instanceof AbstractSliderButton) return;
                    }
                    VirtualMouse.press(0);
                    DeckKeyboard.offerTyping(now);
                }
                case X -> {
                    Object next = now instanceof PadSpots own ? own.padExtra() : null;
                    if (next == null) VirtualMouse.press(1);
                    else {
                        targets = Targets.of(now);
                        for (Target target : targets) if (target.of().equals(next)) go(target);
                    }
                }
                case Y -> VirtualMouse.shiftClick();
                case B, MENU -> VirtualKeys.key(GLFW.GLFW_KEY_ESCAPE);
                case VIEW -> {
                    if (now instanceof AbstractContainerScreen<?> || pointerOnly(now)) VirtualKeys.key(GLFW.GLFW_KEY_ESCAPE);
                    else MenuPad.turn(now, 1, true);
                }
                case L1, R1 -> {
                    turn(now, each == PadButton.R1 ? 1 : -1);
                    if (Minecraft.getInstance().screen == now && !free && !(now instanceof AbstractContainerScreen<?>) && !(targets = Targets.of(now)).isEmpty()) go(first(now));
                }
                case L4 -> { // throws away what is lit up
                    if (now instanceof AbstractContainerScreen<?>) VirtualKeys.strike(Minecraft.getInstance().options.keyDrop);
                }
                case R3 -> VirtualKeys.strike(Bindings.key("key.jei.showRecipe"));
                case L5 -> VirtualKeys.quietly(GLFW.GLFW_KEY_LEFT_SHIFT, true);
                default -> {}
            }
            if (Minecraft.getInstance().screen != now) return;
        }
        if ((up & PadButton.L5.mask()) != 0) VirtualKeys.quietly(GLFW.GLFW_KEY_LEFT_SHIFT, false);
    }

    // ---- walking

    private static void go(Target to) {
        free = false;
        if (screen instanceof PadSpots own && to.of() instanceof Targets.Spot spot) {
            var fit = MenuPad.fit(screen);
            float scale = fit == null ? 1 : fit.scale();
            float[] by = own.padShow(spot.x(), spot.y(), (float) to.w() / scale, (float) to.h() / scale);
            if (by[0] != 0 || by[1] != 0) to = new Target(new Targets.Spot(spot.x() + by[0], spot.y() + by[1]), to.x() + by[0] * scale, to.y() + by[1] * scale, to.w(), to.h());
        }
        at = to;
        movedAt = System.nanoTime();
        VirtualMouse.move(to.midX(), to.midY());
    }

    private static void step(Screen now, int dx, int dy) {
        walked = true;
        if (targets.isEmpty()) {
            // windows that answer to the arrow keys
            if (dx != 0 || dy != 0) VirtualKeys.key(dx < 0 ? GLFW.GLFW_KEY_LEFT : dx > 0 ? GLFW.GLFW_KEY_RIGHT : dy < 0 ? GLFW.GLFW_KEY_UP : GLFW.GLFW_KEY_DOWN);
            return;
        }
        if (at == null || free) {
            // begin with what is nearest to the pointer
            double x = VirtualMouse.x(), y = VirtualMouse.y();
            Target best = null;
            double least = Double.MAX_VALUE;
            for (Target each : targets) {
                double far = Math.hypot(Math.max(0, Math.abs(x - each.midX()) - each.w() / 2), Math.max(0, Math.abs(y - each.midY()) - each.h() / 2));
                if (far < least) {
                    least = far;
                    best = each;
                }
            }
            freeWanted = false;
            go(best);
            return;
        }
        if (dx != 0 && slide(at.of(), dx)) return;
        if (dy != 0 && inList(now) && !MenuPad.isTab(at.of()) && scrollTo(now, dy)) return;
        Target next = next(at, dx, dy);
        if (next != null) go(next);
        else if (dy != 0) {
            List<Target> before = targets;
            VirtualMouse.scroll(-dy);
            targets = Targets.of(now);
            if (!targets.equals(before)) follow();
        }
    }

    @Nullable
    private static Target next(Target from, int dx, int dy) {
        Target best = null;
        double least = Double.POSITIVE_INFINITY;
        for (Target each : targets) {
            if (each.of().equals(from.of())) continue;
            double far = from.to(each, dx, dy);
            if (far < least) {
                least = far;
                best = each;
            }
        }
        return best;
    }

    /** At the end of what a list shows it moves on, before the stick leaves it for what is below. */
    private static boolean scrollTo(Screen now, int dy) {
        Target next = next(at, 0, dy);
        boolean leaving = next == null || next.midX() < at.x() || next.midX() > at.x() + at.w() && at.w() > 60 || Math.abs(next.midY() - at.midY()) > at.h() * 1.9;
        if (!leaving || !Targets.more(now, at, dy)) return false;
        Target from = at;
        targets = Targets.of(now);
        // the same place on the screen now has the next thing in it
        Target best = null;
        double least = Double.MAX_VALUE;
        for (Target each : targets) {
            double far = Math.abs(each.midX() - from.midX()) + Math.abs(each.midY() - from.midY());
            if (far < least) {
                least = far;
                best = each;
            }
        }
        if (best != null) go(best);
        return true;
    }

    private static boolean inList(Screen now) {
        return !(now instanceof AbstractContainerScreen<?>);
    }

    /** Things move while a window comes in, and get made anew when it changes: stay on the same one, or the one in its place. */
    private static void follow() {
        if (at == null || free) return;
        Target same = null, near = null;
        double least = Double.MAX_VALUE;
        for (Target each : targets) {
            if (each.of().equals(at.of())) same = each;
            double far = Math.hypot(each.midX() - at.midX(), each.midY() - at.midY());
            if (far < least) {
                least = far;
                near = each;
            }
        }
        if (same == null && !walked) { // it was still filling up
            go(first(screen));
            return;
        }
        Object chosen = same == null ? MenuPad.chosen(screen) : null;
        if (chosen != null) for (Target each : targets) if (each.of() == chosen) near = each;
        Target to = same != null ? same : near;
        if (to == null) {
            at = null;
            return;
        }
        if (Math.abs(to.midX() - at.midX()) > .2 || Math.abs(to.midY() - at.midY()) > .2) VirtualMouse.move(to.midX(), to.midY());
        at = to;
    }

    private static void point(double dx, double dy) {
        // slower over something, so that it is easier to stop there
        double slow = 1, x = VirtualMouse.x(), y = VirtualMouse.y();
        for (Target each : targets) if (each.w() < 60 && each.has(x, y)) slow = .6;
        free = true;
        VirtualMouse.move(x + dx * slow, y + dy * slow);
    }

    // ---- sliders and tabs

    private static boolean slide(Object of, int by) {
        if (MenuPad.slide(of, by)) return true;
        if (!(of instanceof AbstractSliderButton slider)) return false;
        Double value = ObfuscationReflectionHelper.getPrivateValue(AbstractSliderButton.class, slider, "f_93577_"); // value
        double wide = slider.getWidth() - 8, step = Math.max(1, wide / 50), x = slider.getX() + 4 + Math.max(0, Math.min(wide, value * wide + by * step));
        slider.mouseClicked(x, slider.getY() + 5, 0);
        slider.mouseReleased(x, slider.getY() + 5, 0);
        return true;
    }

    private static void turn(Screen now, int by) {
        if (now instanceof CreativeModeInventoryScreen creative) {
            CreativeTabsScreenPage page = ObfuscationReflectionHelper.getPrivateValue(CreativeModeInventoryScreen.class, creative, "currentPage");
            CreativeModeTab open = ObfuscationReflectionHelper.getPrivateValue(CreativeModeInventoryScreen.class, creative, "f_98507_"); // selectedTab
            List<CreativeModeTab> tabs = new ArrayList<>(page.getVisibleTabs());
            try {
                ObfuscationReflectionHelper.findMethod(CreativeModeInventoryScreen.class, "m_98560_", CreativeModeTab.class).invoke(creative, tabs.get(Math.floorMod(tabs.indexOf(open) + by, tabs.size()))); // selectTab
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
            return;
        }
        if (now instanceof PadSpots own && own.padTurn(by) || Targets.blocks(now) && BlockPad.turn(now, by) || MenuPad.turn(now, by, false)) return;
        VirtualKeys.key(by > 0 ? GLFW.GLFW_KEY_PAGE_DOWN : GLFW.GLFW_KEY_PAGE_UP);
    }

    /** Which buttons the line at the bottom explains. */
    static List<Object[]> hints(Screen now) {
        List<Object[]> all = new ArrayList<>();
        if (DeckKeyboard.open()) return DeckKeyboard.hints();
        List<Object[]> building = BuildPad.hints(now);
        if (building != null) return building;
        if (pointerOnly(now)) {
            all.add(new Object[]{PadButton.LSTICK, "map"});
            all.add(new Object[]{PadButton.RPAD, "point"});
            all.add(new Object[]{PadButton.A, "click"});
            all.add(new Object[]{PadButton.X, "more"});
            all.add(new Object[]{PadButton.R2, "nearer"});
        } else if (now instanceof AbstractContainerScreen<?> box) {
            boolean something = !box.getMenu().getCarried().isEmpty(), slot = at == null || free || at.of() instanceof Slot;
            if (slot) {
                all.add(new Object[]{PadButton.A, something ? "put" : "take"});
                all.add(new Object[]{PadButton.X, something ? "put_one" : "half"});
                if (!something) all.add(new Object[]{PadButton.Y, "across"});
                if (!something) all.add(new Object[]{PadButton.L4, "drop"});
            } else all.add(new Object[]{PadButton.A, "choose"});
        } else {
            if (targets.isEmpty()) all.add(new Object[]{PadButton.LSTICK, "point"});
            all.add(new Object[]{PadButton.A, "choose"});
            if (now instanceof PadSpots && at != null && at.of() instanceof Targets.Spot && now.getClass().getSimpleName().equals("SkillBook")) all.add(new Object[]{PadButton.X, "learn"});
        }
        if (MenuPad.hasTabs(now) || now instanceof CreativeModeInventoryScreen || Targets.blocks(now) && BlockPad.pages(now)) {
            all.add(new Object[]{PadButton.L1, null});
            all.add(new Object[]{PadButton.R1, "pages"});
        }
        all.add(new Object[]{PadButton.B, "back"});
        return all;
    }
}
