package studio.boloto.vatracolonies.deck;

import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.Minecraft;

/** Moves a map with the stick, by pulling it with the mouse and taking hold again in the middle whenever the edge comes near. */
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
            VirtualMouse.release();
            VirtualMouse.move(x = w / 2, y = h / 2);
            VirtualMouse.press(0);
            on = true;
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
