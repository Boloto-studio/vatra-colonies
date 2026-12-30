package studio.boloto.vatracolonies.menus;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

/**
 * Places a menu drawn for 640 by 360 units (interface size 3 on a full HD screen) on a window of any size. On a bigger one the menu stays the
 * size the player chose, on a smaller one it shrinks as a whole, so nothing can end up outside.
 */
public record Fit(float scale, int x, int y, int width, int height) {
    public static final int W = 640, H = 360;

    /** @param middle whether the menu is in the middle of a wide window, or at its left edge */
    public static Fit of(int width, int height, boolean middle) {
        double pixels = Minecraft.getInstance().getWindow().getGuiScale();
        float scale = Math.min(1, Math.min((float) width / W, (float) height / H));
        if (scale < 1) {
            // whole pixels stay sharp, but only while that isn't tiny
            int whole = (int) Math.floor(scale * pixels + 1e-3);
            // on fine screens half a pixel more doesn't show, and squarer ones need the room
            if (whole >= 3 && scale * pixels >= whole + .5) scale = (float) ((whole + .5) / pixels);
            else if (whole >= 2) scale = (float) (whole / pixels);
        }
        return new Fit(scale, middle ? Math.max(0, Math.round((width - W * scale) / 2)) : 0, Math.max(0, Math.round((height - H * scale) / 2)), width, height);
    }

    public double toX(double mouse) {
        return (mouse - x) / scale;
    }

    public double toY(double mouse) {
        return (mouse - y) / scale;
    }

    /** The window's edges, seen from the menu. */
    public int left() {
        return (int) Math.floor(-x / scale);
    }

    public int top() {
        return (int) Math.floor(-y / scale);
    }

    public int right() {
        return (int) Math.ceil((width - x) / scale);
    }

    public int bottom() {
        return (int) Math.ceil((height - y) / scale);
    }

    public void push(GuiGraphics g) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(scale, scale, 1);
    }

    /** Only draws inside a part of the menu; ends with disableScissor. */
    public void clip(GuiGraphics g, float x0, float y0, float x1, float y1) {
        g.enableScissor((int) Math.floor(x + x0 * scale), (int) Math.floor(y + y0 * scale), (int) Math.ceil(x + x1 * scale), (int) Math.ceil(y + y1 * scale));
    }
}
