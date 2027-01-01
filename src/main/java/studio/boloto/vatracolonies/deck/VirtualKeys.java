package studio.boloto.vatracolonies.deck;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraftforge.client.settings.KeyModifier;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

/**
 * Presses the key an action is set to, the way the keyboard would. So every mod hears it as it always does, and a player's own keys keep working.
 */
public final class VirtualKeys {
    public interface Typist {
        void vatra$type(long window, int letter, int modifiers);
    }

    public interface Clicked {
        void vatra$click();
    }

    private record Later(KeyMapping key, int at) {}

    /** While one of our own events is on its way through the game. */
    static boolean ours;
    private static final Map<InputConstants.Key, Integer> held = new HashMap<>();
    private static final Set<KeyMapping> down = new HashSet<>();
    /** Keys that only count as held when asked for, without the game being told. */
    private static final Set<Integer> quiet = new HashSet<>();
    private static final List<Later> later = new ArrayList<>();
    @Nullable
    private static KeyModifier asked;
    private static int ticks;

    private VirtualKeys() {}

    /** For the game's own question whether a key is down. Null: ask the keyboard. */
    @Nullable
    public static Boolean down(int key) {
        if (key >= GLFW.GLFW_KEY_LEFT_SHIFT && key <= GLFW.GLFW_KEY_RIGHT_SUPER) {
            // sprinting with Ctrl must not turn the next button into Ctrl and that
            if (asked != null) return key == modifier(asked);
            if (quiet.contains(key)) return true;
            return Minecraft.getInstance().screen != null && holds(key) ? true : null;
        }
        return !held.isEmpty() && holds(key) || !quiet.isEmpty() && quiet.contains(key) ? true : null;
    }

    private static boolean holds(int key) {
        return held.containsKey(InputConstants.Type.KEYSYM.getOrCreate(key));
    }

    private static int modifier(KeyModifier modifier) {
        return switch (modifier) {
            case CONTROL -> GLFW.GLFW_KEY_LEFT_CONTROL;
            case SHIFT -> GLFW.GLFW_KEY_LEFT_SHIFT;
            case ALT -> GLFW.GLFW_KEY_LEFT_ALT;
            default -> -1;
        };
    }

    private static int bits(KeyModifier modifier) {
        return switch (modifier) {
            case CONTROL -> GLFW.GLFW_MOD_CONTROL;
            case SHIFT -> GLFW.GLFW_MOD_SHIFT;
            case ALT -> GLFW.GLFW_MOD_ALT;
            default -> 0;
        };
    }

    static void press(@Nullable KeyMapping mapping) {
        if (mapping == null || !down.add(mapping)) return;
        if (mapping.isUnbound()) {
            if (Minecraft.getInstance().screen != null) return;
            mapping.setDown(true);
            ((Clicked) mapping).vatra$click();
            return;
        }
        held.merge(mapping.getKey(), 1, Integer::sum);
        if (modifier(mapping.getKeyModifier()) > 0) quiet.add(modifier(mapping.getKeyModifier()));
        send(mapping.getKey(), mapping.getKeyModifier(), GLFW.GLFW_PRESS);
    }

    static void release(@Nullable KeyMapping mapping) {
        if (mapping == null || !down.remove(mapping)) return;
        if (mapping.isUnbound()) {
            mapping.setDown(false);
            return;
        }
        boolean last = held.merge(mapping.getKey(), -1, Integer::sum) <= 0;
        if (last) held.remove(mapping.getKey());
        quiet.remove(modifier(mapping.getKeyModifier()));
        if (last) send(mapping.getKey(), mapping.getKeyModifier(), GLFW.GLFW_RELEASE);
    }

    /** Presses it for a moment. */
    static void tap(@Nullable KeyMapping mapping, int time) {
        if (mapping == null || down.contains(mapping)) return;
        press(mapping);
        later.add(new Later(mapping, ticks + time));
    }

    static boolean isHeld(@Nullable KeyMapping mapping) {
        return down.contains(mapping);
    }

    static void tick() {
        ticks++;
        for (Later each : List.copyOf(later)) {
            if (each.at > ticks) continue;
            later.remove(each);
            release(each.key);
        }
    }

    static void releaseAll() {
        later.clear();
        for (KeyMapping each : List.copyOf(down)) release(each);
        held.clear();
        quiet.clear();
    }

    /** The game forgets what is held when a window closes. */
    static void again() {
        for (KeyMapping each : down) if (!each.isDown() && !(each instanceof net.minecraft.client.ToggleKeyMapping)) each.setDown(true);
    }

    /** Only answers "yes" when something asks for this key. */
    static void quietly(int key, boolean hold) {
        if (hold) quiet.add(key);
        else quiet.remove(key);
    }

    /** One press of a key that no action stands for, such as Escape. */
    static void key(int key) {
        key(key, KeyModifier.NONE);
    }

    static void key(int key, KeyModifier with) {
        InputConstants.Key pressed = InputConstants.Type.KEYSYM.getOrCreate(key);
        send(pressed, with, GLFW.GLFW_PRESS);
        send(pressed, with, GLFW.GLFW_RELEASE);
    }

    /** An action's key pressed and let go at once, for windows that answer to it. */
    static void strike(@Nullable KeyMapping mapping) {
        if (mapping == null || mapping.isUnbound()) return;
        send(mapping.getKey(), mapping.getKeyModifier(), GLFW.GLFW_PRESS);
        send(mapping.getKey(), mapping.getKeyModifier(), GLFW.GLFW_RELEASE);
    }

    static void type(String letters) {
        Minecraft game = Minecraft.getInstance();
        run(KeyModifier.NONE, () -> letters.codePoints().forEach(letter -> ((Typist) game.keyboardHandler).vatra$type(game.getWindow().getWindow(), letter, 0)));
    }

    private static void send(InputConstants.Key key, KeyModifier with, int action) {
        Minecraft game = Minecraft.getInstance();
        long window = game.getWindow().getWindow();
        run(with, () -> {
            if (key.getType() == InputConstants.Type.MOUSE) ((VirtualMouse.Handler) game.mouseHandler).vatra$press(window, key.getValue(), action, bits(with));
            else if (key.getType() == InputConstants.Type.KEYSYM) game.keyboardHandler.keyPress(window, key.getValue(), GLFW.glfwGetKeyScancode(key.getValue()), action, bits(with));
            else game.keyboardHandler.keyPress(window, -1, key.getValue(), action, bits(with));
        });
    }

    private static void run(KeyModifier with, Runnable event) {
        KeyModifier before = asked;
        boolean mine = ours;
        asked = with;
        ours = true;
        try {
            event.run();
        } finally {
            asked = before;
            ours = mine;
        }
    }
}
