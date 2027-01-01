package studio.boloto.vatracolonies.deck;

import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.lwjgl.glfw.GLFW;

/**
 * Every mouse and key event of the game comes through here. It can be our own, a finger on the screen, a real mouse or keyboard, or an echo: Steam's
 * button layouts turn the Deck's buttons into keys, mouse or both, and the mod has already read those buttons itself.
 */
public final class InputGate {
    private static final long ECHO = 130_000_000L, FINGER = 90_000_000L, ROLLING = 1_200_000_000L;
    private static final Set<Integer> keys = new HashSet<>(), clicks = new HashSet<>();
    private static double lastX, lastY, far;
    private static long lastMove, farSince, padTouched, calm;
    private static Screen seen;
    private static boolean jumped;

    private InputGate() {}

    /** Right after a window opens or closes the game puts the mouse in the middle by itself. */
    static void frame(long now, PadReader.State pad) {
        Screen screen = Minecraft.getInstance().screen;
        if (screen != seen) {
            seen = screen;
            calm = now;
        }
        if (pad.sensor(PadButton.RPAD_TOUCH) || pad.sensor(PadButton.LPAD_TOUCH)) padTouched = now;
    }

    private static boolean echo() {
        return PadReader.there() && System.nanoTime() - PadReader.changed < ECHO;
    }

    static boolean finger() {
        return System.nanoTime() - PadReader.finger < FINGER;
    }

    /** @return true to keep the event from the game */
    public static boolean moved(double x, double y) {
        if (VirtualKeys.ours || !Deck.running()) return false;
        long now = System.nanoTime();
        double by = Math.hypot(x - lastX, y - lastY);
        // without the touchscreen's own word, a finger is a mouse that jumps after resting
        jumped = by > 24 && now - lastMove > 200_000_000L;
        lastX = x;
        lastY = y;
        lastMove = now;
        if (TouchHand.down()) {
            TouchHand.move(x, y);
            return true;
        }
        if (finger()) return true;
        if (echo() || PadReader.there() && now - padTouched < ROLLING) return true; // a trackpad's pointer rolls on for a moment
        if (Deck.keyboard()) return false;
        if (now - farSince > 400_000_000L) {
            far = 0;
            farSince = now;
        }
        if (now - calm > 250_000_000L && !jumped) far += by;
        if (far < 30) return true;
        Deck.used(Deck.Hand.KEYBOARD);
        return false;
    }

    public static boolean clicked(int button, int action) {
        if (VirtualKeys.ours || !Deck.running()) return false;
        if (action == GLFW.GLFW_RELEASE) {
            if (button == 0 && TouchHand.down()) {
                TouchHand.up();
                return true;
            }
            return clicks.remove(button);
        }
        if (button == 0 && (finger() || !echo() && !Deck.keyboard() && jumped && System.nanoTime() - lastMove < 40_000_000L)) {
            Deck.awake();
            TouchHand.begin(lastX, lastY);
            return true;
        }
        if (echo()) {
            clicks.add(button);
            return true;
        }
        Deck.awake();
        Deck.used(Deck.Hand.KEYBOARD);
        return false;
    }

    public static boolean scrolled() {
        if (VirtualKeys.ours || !Deck.running()) return false;
        if (finger() || echo() || PadReader.there() && System.nanoTime() - padTouched < ROLLING) return true;
        Deck.used(Deck.Hand.KEYBOARD);
        return false;
    }

    public static boolean key(int key, int action) {
        if (VirtualKeys.ours || !Deck.running()) return false;
        if (action != GLFW.GLFW_PRESS) {
            if (action == GLFW.GLFW_RELEASE) return keys.remove(key);
            return keys.contains(key);
        }
        if (echo()) {
            keys.add(key);
            return true;
        }
        Deck.awake();
        Deck.used(Deck.Hand.KEYBOARD);
        return false;
    }

    public static boolean typed() {
        return !VirtualKeys.ours && Deck.running() && echo();
    }
}
