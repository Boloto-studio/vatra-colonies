package studio.boloto.vatracolonies.hud;

import com.mojang.logging.LogUtils;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.function.Supplier;
import net.minecraft.util.Mth;
import net.minecraftforge.fml.ModList;

/**
 * Cold Sweat's two temperatures, from the values it keeps for its own display. The air around the player only becomes a problem once it
 * is out of the bearable range; from then on the body's core slowly follows it, and hurts at 100 either way.
 */
final class ColdBody {
    private static Field body, world, coldest, hottest, thermometer;
    private static Method convert, severity;
    private static Object celsius, fahrenheit, minecraft;
    private static Supplier<?> usesCelsius;

    static {
        if (ModList.get().isLoaded("cold_sweat")) {
            try {
                Class<?> overlays = Class.forName("com.momosoftworks.coldsweat.client.gui.Overlays");
                world = field(overlays, "WORLD_TEMP");
                coldest = field(overlays, "PLAYER_MIN_TEMP");
                hottest = field(overlays, "PLAYER_MAX_TEMP");
                thermometer = field(overlays, "ADVANCED_WORLD_TEMP");
                severity = overlays.getMethod("getGaugeSeverity", double.class, double.class, double.class);
                Class<?> units = Class.forName("com.momosoftworks.coldsweat.api.util.Temperature$Units");
                convert = Class.forName("com.momosoftworks.coldsweat.api.util.Temperature").getMethod("convert", double.class, units, units, boolean.class);
                celsius = field(units, "C").get(null);
                fahrenheit = field(units, "F").get(null);
                minecraft = field(units, "MC").get(null);
                Object setting = field(Class.forName("com.momosoftworks.coldsweat.config.ConfigSettings"), "CELSIUS").get(null);
                Method get = setting.getClass().getMethod("get");
                usesCelsius = () -> {
                    try {
                        return get.invoke(setting);
                    } catch (ReflectiveOperationException e) {
                        return true;
                    }
                };
                body = field(overlays, "BODY_TEMP"); // last: it says whether the rest was found
            } catch (ReflectiveOperationException e) {
                LogUtils.getLogger().warn("Can't read the temperature from Cold Sweat, so the HUD won't show it", e);
            }
        }
    }

    private ColdBody() {}

    private static Field field(Class<?> owner, String name) throws NoSuchFieldException {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    static boolean known() {
        return body != null;
    }

    /** The body's core: 0 is fine, below is cold, above is hot. It hurts from 100 on and stops at 150. */
    static double core() {
        try {
            return body.getDouble(null);
        } catch (IllegalAccessException e) {
            return 0;
        }
    }

    /** The air: from -4, freezing, to 4, too hot. Only at -4 and 4 does the core change. */
    static int air() {
        try {
            Object shown = Boolean.TRUE.equals(usesCelsius.get()) ? celsius : fahrenheit;
            double air = (double) convert.invoke(null, world.getDouble(null), shown, minecraft, true);
            return Mth.clamp((int) severity.invoke(null, air, coldest.getDouble(null), hottest.getDouble(null)), -4, 4);
        } catch (ReflectiveOperationException e) {
            return 0;
        }
    }

    /** The temperature around the player, or null without a thermometer. */
    static String degrees() {
        try {
            return thermometer.getBoolean(null) ? Math.round(world.getDouble(null)) + "\u00B0" : null;
        } catch (IllegalAccessException e) {
            return null;
        }
    }
}
