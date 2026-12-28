package studio.boloto.vatracolonies.menus;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import studio.boloto.vatracolonies.hud.HudConfig;

/** Timing for the menu animations. */
public final class Motion {
    private Motion() {}

    /** Whether nothing should move: our "Less motion" is on, or Minecraft's own distortion effects are at zero. */
    public static boolean still() {
        return HudConfig.calm() || Minecraft.getInstance().options.screenEffectScale().get() <= 0;
    }

    public static long now() {
        return Util.getMillis();
    }

    /** @return 0 before a start, 1 once the time has passed */
    public static float part(long since, float delay, float length) {
        return still() ? 1 : Math.max(0, Math.min(1, (now() - since - delay) / length));
    }

    /** Fast at first, a little too far, then back: what the preview's boards do when they come in. */
    public static float settle(float t) {
        float k = t - 1;
        return 1 + 2.2f * k * k * k + 1.2f * k * k;
    }
}
