package studio.boloto.vatracolonies.deck;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraftforge.fml.ModList;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;
import studio.boloto.vatracolonies.menus.MenuPad;

/**
 * Placing buildings. In the city view (RTS Camera) the sticks fly the camera and the pointer stays in the middle of the free part of the screen: hold A
 * and the building comes along. Without it the stick walks over the window's buttons as usual, and a few buttons turn and raise the building.
 */
final class BuildPad {
    private static final boolean CITY = ModList.get().isLoaded("rtscamera");
    private static final Map<PadButton, String> MOVES = Map.of(PadButton.L1, "key.structurize.rotate_ccw", PadButton.R1, "key.structurize.rotate_cw", PadButton.L2, "key.structurize.move_down", PadButton.R2, "key.structurize.move_up",
            PadButton.Y, "key.structurize.mirror", PadButton.MENU, "key.structurize.place", PadButton.UP, "key.structurize.move_forward", PadButton.DOWN, "key.structurize.move_back",
            PadButton.LEFT, "key.structurize.move_left", PadButton.RIGHT, "key.structurize.move_right");
    private static Method session, over, turn, zoom;
    private static boolean broken, buttons, fast, was;
    private static double x, y;

    private BuildPad() {}

    /** Whether the city view is on under this window. */
    static boolean city(@Nullable Screen screen) {
        if (!CITY || broken || screen == null) return false;
        try {
            if (session == null) {
                Class<?> view = Class.forName("com.rtscamera.client.RtsController");
                turn = view.getMethod("rotateBy", float.class, float.class);
                zoom = view.getMethod("zoom", double.class);
                over = view.getMethod("buildTool");
                session = view.getMethod("isSessionScreen", Object.class);
            }
            return (boolean) session.invoke(null, screen);
        } catch (ReflectiveOperationException | LinkageError e) {
            broken = true;
            com.mojang.logging.LogUtils.getLogger().warn("The Deck's buttons can't fly the city view", e);
            return false;
        }
    }

    /** Whether the stick moves the camera at the moment and not from button to button. */
    static boolean world(Screen screen) {
        return city(screen) && !buttons;
    }

    /** Whether a place on the screen is the ground seen from above, where a finger pulls the building along. */
    static boolean ground(Screen screen, double px, double py) {
        if (!city(screen)) return false;
        try {
            Object tool = over.invoke(null);
            return !(boolean) tool.getClass().getMethod("overUi", double.class, double.class).invoke(tool, px, py);
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }

    private static int covered() {
        try {
            Object tool = over.invoke(null);
            return (int) tool.getClass().getMethod("covered").invoke(tool);
        } catch (ReflectiveOperationException e) {
            return 0;
        }
    }

    /** @return whether the buttons were for the building, and not for the window */
    static boolean frame(Screen screen, PadReader.State pad, float[] left, float[] right, long down, long all, float passed) {
        boolean city = city(screen);
        if (city != was) {
            was = city;
            buttons = fast = false;
            keys(null);
            if (city) {
                x = (Minecraft.getInstance().getWindow().getGuiScaledWidth() + covered()) / 2.0;
                y = Minecraft.getInstance().getWindow().getGuiScaledHeight() * .45;
            }
        }
        if (!city) {
            if (!MenuPad.building(screen)) return false;
            for (PadButton each : List.of(PadButton.L1, PadButton.R1, PadButton.L2, PadButton.R2)) if ((down & each.mask()) != 0) VirtualKeys.strike(Bindings.key(MOVES.get(each)));
            return false;
        }
        if ((down & PadButton.VIEW.mask()) != 0) {
            buttons = !buttons;
            keys(null);
            VirtualMouse.release();
            ScreenPad.walk(screen);
            return true;
        }
        if (buttons) return false;
        keys(left);
        if ((down & PadButton.L3.mask()) != 0) fast = !fast;
        if (left[2] == 0) fast = false;
        VirtualKeys.quietly(GLFW.GLFW_KEY_LEFT_CONTROL, fast);
        hold(Minecraft.getInstance().options.keyJump, (all & PadButton.R4.mask()) != 0);
        hold(Minecraft.getInstance().options.keyShift, (all & PadButton.L4.mask()) != 0);
        try {
            if (right[2] > 0) {
                turn.invoke(null, right[0] * right[2] * 130 * passed, 0F);
                if (Math.abs(right[1]) > .25F) zoom.invoke(null, (double) right[1] * right[2] * 9 * passed);
            }
        } catch (ReflectiveOperationException e) {
            broken = true;
        }
        if (pad.sensor(PadButton.RPAD_TOUCH)) {
            if (padWas) {
                x = Math.max(0, Math.min(Minecraft.getInstance().getWindow().getGuiScaledWidth(), x + (pad.rpx() - padX) * 190));
                y = Math.max(0, Math.min(Minecraft.getInstance().getWindow().getGuiScaledHeight(), y - (pad.rpy() - padY) * 120));
            }
            padX = pad.rpx();
            padY = pad.rpy();
        }
        padWas = pad.sensor(PadButton.RPAD_TOUCH);
        if ((all & (PadButton.A.mask() | PadButton.RPAD.mask())) != 0) {
            // the pointer stays while the ground moves below it, so the building has to be told again and again
            VirtualMouse.move(x + ((flip = !flip) ? .6 : 0), y);
            if (!VirtualMouse.holding()) VirtualMouse.press(0);
        } else {
            VirtualMouse.release();
            VirtualMouse.move(x, y);
        }
        for (PadButton each : PadButton.REAL) {
            if ((down & each.mask()) == 0) continue;
            if (each == PadButton.B) VirtualKeys.key(GLFW.GLFW_KEY_ESCAPE);
            else if (each == PadButton.X) VirtualKeys.strike(Bindings.key("key.structurize.rotate_cw"));
            else if (MOVES.containsKey(each)) strike(MOVES.get(each));
            if (Minecraft.getInstance().screen != screen) return true;
        }
        return true;
    }

    private static boolean flip, padWas;
    private static double padX, padY;

    /** In the city view some of these have keys of their own there, which turn the building round its middle. */
    private static void strike(String action) {
        switch (action) {
            case "key.structurize.rotate_cw" -> VirtualKeys.key(GLFW.GLFW_KEY_R);
            case "key.structurize.rotate_ccw" -> VirtualKeys.key(GLFW.GLFW_KEY_F);
            case "key.structurize.move_up" -> VirtualKeys.key(GLFW.GLFW_KEY_PAGE_UP);
            case "key.structurize.move_down" -> VirtualKeys.key(GLFW.GLFW_KEY_PAGE_DOWN);
            default -> VirtualKeys.strike(Bindings.key(action));
        }
    }

    private static void keys(@Nullable float[] stick) {
        var options = Minecraft.getInstance().options;
        hold(options.keyUp, stick != null && stick[1] > .3F);
        hold(options.keyDown, stick != null && stick[1] < -.3F);
        hold(options.keyLeft, stick != null && stick[0] < -.3F);
        hold(options.keyRight, stick != null && stick[0] > .3F);
        if (stick != null) return;
        hold(options.keyJump, false);
        hold(options.keyShift, false);
        VirtualKeys.quietly(GLFW.GLFW_KEY_LEFT_CONTROL, false);
    }

    private static void hold(KeyMapping key, boolean on) {
        VirtualKeys.quietly(key.getKey().getValue(), on);
    }

    @Nullable
    static PadButton button(String action) {
        Screen screen = Minecraft.getInstance().screen;
        if (!city(screen) && !MenuPad.building(screen)) return null;
        for (var each : MOVES.entrySet()) if (each.getValue().equals(action) && (world(screen) || each.getKey().ordinal() >= PadButton.L1.ordinal() && each.getKey().ordinal() <= PadButton.R2.ordinal())) return each.getKey();
        return null;
    }

    @Nullable
    static List<Object[]> hints(Screen screen) {
        if (world(screen)) return List.of(new Object[]{PadButton.A, "carry"}, new Object[]{PadButton.L1, null}, new Object[]{PadButton.R1, "turn"}, new Object[]{PadButton.Y, "mirror"}, new Object[]{PadButton.DPAD, "nudge"},
                new Object[]{PadButton.L2, null}, new Object[]{PadButton.R2, "height"}, new Object[]{PadButton.MENU, "build"}, new Object[]{PadButton.VIEW, "buttons"});
        if (city(screen)) return List.of(new Object[]{PadButton.A, "choose"}, new Object[]{PadButton.VIEW, "camera"}, new Object[]{PadButton.B, "back"});
        if (MenuPad.building(screen)) return List.of(new Object[]{PadButton.A, "choose"}, new Object[]{PadButton.L1, null}, new Object[]{PadButton.R1, "turn"}, new Object[]{PadButton.L2, null}, new Object[]{PadButton.R2, "height"}, new Object[]{PadButton.B, "back"});
        return null;
    }

    static double pointerX() {
        return x;
    }

    static double pointerY() {
        return y;
    }
}
