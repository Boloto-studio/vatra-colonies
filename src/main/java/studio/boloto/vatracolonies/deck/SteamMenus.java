package studio.boloto.vatracolonies.deck;

import java.nio.ByteBuffer;
import org.lwjgl.glfw.GLFW;

/**
 * Steam's own menus lie over the game without telling it, and the buttons pressed there must not do anything in the game. Steam also shows the game a
 * normal gamepad, which falls silent while one of its menus is open: once that gamepad moves again, or anything else arrives, the menu is gone.
 */
final class SteamMenus {
    private static boolean open, mirrored, was;
    private static long pressedAt, openedAt;
    private static int known;

    private SteamMenus() {}

    /** @return whether the buttons belong to Steam at the moment */
    static boolean open(PadReader.State pad, long buttons, long before, long now) {
        boolean steam = pad.sensor(PadButton.STEAM) || pad.sensor(PadButton.DOTS);
        if (steam && !was) {
            open = !open || mirrored;
            openedAt = now;
        }
        was = steam;
        int mirror = mirror();
        boolean alive = mirror != known && mirror != 0;
        known = mirror;
        if ((buttons & ~before) != 0) pressedAt = now;
        if (alive && now - pressedAt < 200_000_000L) mirrored = true;
        if (open && !steam && now - openedAt > 200_000_000L && (alive || !mirrored && (buttons & ~before & PadButton.B.mask()) != 0)) {
            open = false;
            return true; // not this press yet
        }
        return open || steam;
    }

    static void closed() {
        open = false;
    }

    /** All buttons of the gamepads Steam makes, as one number. */
    private static int mirror() {
        int all = 0;
        for (int stick = GLFW.GLFW_JOYSTICK_1; stick <= GLFW.GLFW_JOYSTICK_4; stick++) {
            ByteBuffer buttons = GLFW.glfwJoystickPresent(stick) ? GLFW.glfwGetJoystickButtons(stick) : null;
            if (buttons == null) continue;
            for (int k = 0; k < buttons.limit() && k < 11; k++) if (buttons.get(k) != 0) all |= 1 << k;
        }
        return all;
    }
}
