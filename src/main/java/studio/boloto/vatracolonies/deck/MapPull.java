package studio.boloto.vatracolonies.deck;

import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.Minecraft;

/** Moves a map with the stick, by pulling it with the mouse and taking hold of it again in the middle whenever the edge comes near. */
final class MapPull {
    private static boolean on;
    private static double backX, backY;

    private MapPull() {}

    static void pull(float[] way, float passed) {
        Window window = Minecraft.getInstance().getWindow();
        double w = window.getGuiScaledWidth(), h = window.getGuiScaledHeight(), x = VirtualMouse.x(), y = VirtualMouse.y();
        if (!on) {
            backX = x;
            backY = y;
        }
        if (!on || x < w * .1 || y < h * .1 || x > w * .9 || y > h * .9) {
            // the map has to see the button let go and the new place before it is pressed again, or it jumps back
            VirtualMouse.release();
            VirtualMouse.move(w / 2, h / 2);
            on = true;
            return;
        }
        if (!VirtualMouse.holding()) {
            VirtualMouse.press(0);
            return;
        }
        VirtualMouse.move(x - way[0] * way[2] * 260 * passed, y + way[1] * way[2] * 260 * passed);
    }

    static void stop() {
        if (!on) return;
        on = false;
        VirtualMouse.release();
        VirtualMouse.move(backX, backY);
    }
}
