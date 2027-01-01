package studio.boloto.vatracolonies.deck;

import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.Minecraft;

/** Moves a map with the stick, by pulling it with the mouse and taking hold of it again in the middle whenever the edge comes near. */
final class MapPull {
    /** The map looks at the mouse once a picture, so letting go, moving back and taking hold each get one of their own, or it jumps. */
    private enum Step {REST, FREE, MIDDLE, HOLD}

    private static Step step = Step.REST;
    private static double backX, backY;

    private MapPull() {}

    static void pull(float[] way, float passed) {
        Window window = Minecraft.getInstance().getWindow();
        double w = window.getGuiScaledWidth(), h = window.getGuiScaledHeight(), x = VirtualMouse.x(), y = VirtualMouse.y();
        switch (step) {
            case REST, FREE -> {
                if (step == Step.REST) {
                    backX = x;
                    backY = y;
                }
                VirtualMouse.move(w / 2, h / 2);
                step = Step.MIDDLE;
            }
            case MIDDLE -> {
                VirtualMouse.press(0);
                step = Step.HOLD;
            }
            case HOLD -> {
                if (x < w * .1 || y < h * .1 || x > w * .9 || y > h * .9) {
                    VirtualMouse.release();
                    step = Step.FREE;
                } else VirtualMouse.move(x - way[0] * way[2] * 260 * passed, y + way[1] * way[2] * 260 * passed);
            }
        }
    }

    static void stop() {
        if (step == Step.REST) return;
        if (step == Step.HOLD) {
            VirtualMouse.release();
            step = Step.FREE;
            return;
        }
        step = Step.REST;
        VirtualMouse.move(backX, backY);
    }
}
