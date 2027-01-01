package studio.boloto.vatracolonies.deck;

import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import studio.boloto.vatracolonies.menus.MenuPad;

/**
 * A finger on the screen. A tap is a click. Resting on a slot for half a second picks its whole stack up, which then follows the finger to where it is let go.
 * Two taps send a stack across. Everywhere else the finger pulls lists up and down, and resting on something is a right click.
 */
final class TouchHand {
    static final long REST = 500_000_000L;
    private static final long TWICE = 320_000_000L;
    private static final double STEADY = 7, LINE = 11;

    /** WAIT: can still become anything. PASS: the window gets every movement. CARRY: a stack hangs on the finger. */
    private enum What {NOTHING, WAIT, PASS, ROLL, CARRY, DONE}

    private static What what = What.NOTHING;
    private static double startX, startY, x, y, pulled;
    private static long since, tapped;
    private static Slot tappedOn, from;

    private TouchHand() {}

    static boolean down() {
        return what != What.NOTHING;
    }

    private static void place(double px, double py) {
        Window window = Minecraft.getInstance().getWindow();
        x = px * window.getGuiScaledWidth() / window.getScreenWidth();
        y = py * window.getGuiScaledHeight() / window.getScreenHeight();
    }

    static void begin(double px, double py) {
        Deck.used(Deck.Hand.DECK);
        place(px, py);
        startX = x;
        startY = y;
        pulled = 0;
        since = System.nanoTime();
        what = What.DONE;
        Screen screen = Minecraft.getInstance().screen;
        if (screen == null) return; // in the world a finger does nothing: no swing of the sword, no jump of the view
        ScreenPad.forget();
        if (DeckKeyboard.open() && DeckKeyboard.touch(x, y)) return;
        VirtualMouse.move(x, y);
        what = What.WAIT;
        if (passes(screen)) {
            what = What.PASS;
            VirtualMouse.press(0);
        }
    }

    private static boolean passes(Screen screen) {
        if (ScreenPad.pointerOnly(screen) || BuildPad.ground(screen, x, y) || MenuPad.pulls(screen, x, y)) return true;
        return slider(screen.children());
    }

    private static boolean slider(java.util.List<? extends GuiEventListener> all) {
        for (GuiEventListener each : all) {
            if (each instanceof AbstractSliderButton slider && slider.visible && slider.isMouseOver(x, y)) return true;
            if (each instanceof net.minecraft.client.gui.components.events.ContainerEventHandler more && slider(more.children())) return true;
        }
        return false;
    }

    static void move(double px, double py) {
        double before = y;
        place(px, py);
        switch (what) {
            case PASS, CARRY -> VirtualMouse.move(x, y);
            case WAIT -> {
                if (Math.hypot(x - startX, y - startY) < STEADY) return;
                what = What.ROLL;
                pulled = y - startY;
            }
            case ROLL -> pulled += y - before;
            default -> {}
        }
        while (what == What.ROLL && Math.abs(pulled) >= LINE) {
            VirtualMouse.scroll(Math.signum(pulled));
            pulled -= Math.signum(pulled) * LINE;
        }
    }

    static void frame(long now) {
        if (what != What.WAIT || now - since < REST) return;
        Screen screen = Minecraft.getInstance().screen;
        if (!(screen instanceof AbstractContainerScreen<?> box)) {
            what = What.DONE;
            if (screen != null) VirtualMouse.click(1);
            return;
        }
        Slot slot = slot(box);
        what = What.DONE;
        if (slot == null || !slot.hasItem() || !box.getMenu().getCarried().isEmpty()) return;
        from = slot;
        VirtualMouse.click(0);
        if (box.getMenu().getCarried().isEmpty()) return;
        what = What.CARRY;
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.ITEM_PICKUP, 1.2F, .4F));
    }

    static void up() {
        What was = what;
        what = What.NOTHING;
        Screen screen = Minecraft.getInstance().screen;
        if (screen == null) {
            VirtualMouse.release();
            return;
        }
        if (was == What.PASS) VirtualMouse.release();
        else if (was == What.CARRY) drop((AbstractContainerScreen<?>) screen);
        else if (was == What.WAIT) tap(screen);
    }

    private static void drop(AbstractContainerScreen<?> box) {
        Slot slot = slot(box);
        // let go between slots: back to where it came from, never onto the ground
        if (slot == null || !slot.mayPlace(box.getMenu().getCarried())) VirtualMouse.move(box.getGuiLeft() + from.x + 8, box.getGuiTop() + from.y + 8);
        VirtualMouse.click(0);
        // what was lying there is in the hand now: it goes to the old place
        if (slot != null && slot != from && !box.getMenu().getCarried().isEmpty() && !from.hasItem() && from.mayPlace(box.getMenu().getCarried())) {
            VirtualMouse.move(box.getGuiLeft() + from.x + 8, box.getGuiTop() + from.y + 8);
            VirtualMouse.click(0);
        }
    }

    private static void tap(Screen screen) {
        long now = System.nanoTime();
        Slot slot = screen instanceof AbstractContainerScreen<?> box ? slot(box) : null;
        boolean twice = slot != null && slot == tappedOn && now - tapped < TWICE;
        tapped = twice ? 0 : now;
        tappedOn = slot;
        if (twice) {
            // the first tap picked it up
            AbstractContainerScreen<?> box = (AbstractContainerScreen<?>) screen;
            if (!box.getMenu().getCarried().isEmpty()) press(box, slot, ClickType.PICKUP);
            press(box, slot, ClickType.QUICK_MOVE);
            return;
        }
        VirtualMouse.click(0);
        DeckKeyboard.offerTyping(screen);
    }

    /** Straight to the slot: two quick clicks of the mouse would gather everything of a kind into the hand instead. */
    private static void press(AbstractContainerScreen<?> box, Slot slot, ClickType how) {
        try {
            ObfuscationReflectionHelper.findMethod(AbstractContainerScreen.class, "m_6597_", Slot.class, int.class, int.class, ClickType.class).invoke(box, slot, slot.index, 0, how); // slotClicked
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Slot slot(AbstractContainerScreen<?> box) {
        for (Slot slot : box.getMenu().slots) {
            if (!slot.isActive()) continue;
            double sx = x - box.getGuiLeft() - slot.x, sy = y - box.getGuiTop() - slot.y;
            if (sx >= -1 && sy >= -1 && sx < 17 && sy < 17) return slot;
        }
        return null;
    }

    /** How far the half second has gone, from 0 to 1, for the ring around the finger. Negative when nothing is being waited for. */
    static float waited() {
        if (what != What.WAIT || !(Minecraft.getInstance().screen instanceof AbstractContainerScreen<?> box) || !box.getMenu().getCarried().isEmpty()) return -1;
        Slot slot = slot(box);
        float part = (System.nanoTime() - since) / (float) REST;
        return slot == null || !slot.hasItem() || part < .25F ? -1 : Math.min(1, part);
    }

    static double x() {
        return x;
    }

    static double y() {
        return y;
    }
}
