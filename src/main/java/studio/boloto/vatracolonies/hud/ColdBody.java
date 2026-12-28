package studio.boloto.vatracolonies.hud;

import com.mojang.logging.LogUtils;
import java.lang.reflect.Field;
import net.minecraftforge.fml.ModList;

/** How warm the player is, from the values Cold Sweat keeps for its own display. */
final class ColdBody {
    /** -100 to 100 is bearable, beyond that it hurts. */
    private static Field body, world, thermometer;

    static {
        if (ModList.get().isLoaded("cold_sweat")) {
            try {
                Class<?> overlays = Class.forName("com.momosoftworks.coldsweat.client.gui.Overlays");
                Field b = field(overlays, "BODY_TEMP"), w = field(overlays, "WORLD_TEMP"), t = field(overlays, "ADVANCED_WORLD_TEMP");
                body = b;
                world = w;
                thermometer = t;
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

    /** 0 icy, 1 cold, 2 fine, 3 warm, 4 hot. */
    static int feeling() {
        try {
            double t = body.getDouble(null);
            return t <= -100 ? 0 : t < -40 ? 1 : t <= 40 ? 2 : t < 100 ? 3 : 4;
        } catch (IllegalAccessException e) {
            return 2;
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
