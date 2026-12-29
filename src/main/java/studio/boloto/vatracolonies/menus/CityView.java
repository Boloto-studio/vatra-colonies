package studio.boloto.vatracolonies.menus;

import com.mojang.logging.LogUtils;
import java.lang.reflect.Method;
import java.util.function.BiPredicate;
import net.minecraft.client.gui.screens.Screen;

/** The view from above, which is the RTS Camera mod's. Without that mod there is no button for it. */
final class CityView {
    private static Method toggle, active, problem;

    static {
        if (OtherMods.has("rtscamera")) {
            try {
                Class<?> api = Class.forName("com.rtscamera.api.RtsCameraApi");
                problem = api.getMethod("whyNotRtsView");
                active = api.getMethod("isInRtsView");
                toggle = api.getMethod("toggleRtsView", Screen.class, BiPredicate.class, int.class);
            } catch (ReflectiveOperationException e) {
                LogUtils.getLogger().error("Vatra: this RTS Camera is too old for the building window", e);
            }
        }
    }

    private CityView() {}

    static boolean there() {
        return toggle != null;
    }

    static boolean on() {
        try {
            return toggle != null && (boolean) active.invoke(null);
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }

    /** Why it can't be used here, or null. */
    @org.jetbrains.annotations.Nullable
    static net.minecraft.network.chat.Component problem() {
        try {
            return on() ? null : (net.minecraft.network.chat.Component) problem.invoke(null);
        } catch (ReflectiveOperationException e) {
            return null;
        }
    }

    static void toggle(Screen screen, BiPredicate<Double, Double> over, int covered) {
        try {
            toggle.invoke(null, screen, over, covered);
        } catch (ReflectiveOperationException e) {
            LogUtils.getLogger().error("Vatra: the city view failed", e);
        }
    }
}
