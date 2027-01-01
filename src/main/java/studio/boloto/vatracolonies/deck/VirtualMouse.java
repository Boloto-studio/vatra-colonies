package studio.boloto.vatracolonies.deck;

import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

/** Moves and clicks the game's mouse without one. Positions are in the interface's units. */
public final class VirtualMouse {
    public interface Handler {
        void vatra$move(long window, double x, double y);

        void vatra$press(long window, int button, int action, int modifiers);

        void vatra$scroll(long window, double x, double y);
    }

    private static int held = -1;

    private VirtualMouse() {}

    static double x() {
        Window window = Minecraft.getInstance().getWindow();
        return Minecraft.getInstance().mouseHandler.xpos() * window.getGuiScaledWidth() / window.getScreenWidth();
    }

    static double y() {
        Window window = Minecraft.getInstance().getWindow();
        return Minecraft.getInstance().mouseHandler.ypos() * window.getGuiScaledHeight() / window.getScreenHeight();
    }

    static void move(double x, double y) {
        Minecraft game = Minecraft.getInstance();
        Window window = game.getWindow();
        double px = Math.max(0, Math.min(window.getScreenWidth() - 1, x * window.getScreenWidth() / window.getGuiScaledWidth()));
        double py = Math.max(0, Math.min(window.getScreenHeight() - 1, y * window.getScreenHeight() / window.getGuiScaledHeight()));
        if (game.mouseHandler.isMouseGrabbed() || Math.abs(px - game.mouseHandler.xpos()) < .01 && Math.abs(py - game.mouseHandler.ypos()) < .01) return;
        run(() -> handler().vatra$move(window.getWindow(), px, py));
    }

    static void press(int button) {
        if (held >= 0) release();
        held = button;
        run(() -> handler().vatra$press(window(), button, GLFW.GLFW_PRESS, 0));
    }

    static void release() {
        if (held < 0) return;
        int button = held;
        held = -1;
        run(() -> handler().vatra$press(window(), button, GLFW.GLFW_RELEASE, 0));
    }

    static boolean holding() {
        return held >= 0;
    }

    static void click(int button) {
        press(button);
        release();
    }

    /** A click with Shift held. */
    static void shiftClick() {
        VirtualKeys.quietly(GLFW.GLFW_KEY_LEFT_SHIFT, true);
        try {
            click(0);
        } finally {
            VirtualKeys.quietly(GLFW.GLFW_KEY_LEFT_SHIFT, false);
        }
    }

    static void scroll(double amount) {
        run(() -> handler().vatra$scroll(window(), 0, amount));
    }

    private static long window() {
        return Minecraft.getInstance().getWindow().getWindow();
    }

    private static Handler handler() {
        return (Handler) Minecraft.getInstance().mouseHandler;
    }

    private static void run(Runnable event) {
        boolean before = VirtualKeys.ours;
        VirtualKeys.ours = true;
        try {
            event.run();
        } finally {
            VirtualKeys.ours = before;
        }
    }
}
