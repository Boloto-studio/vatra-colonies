package studio.boloto.vatracolonies.hud;

import java.lang.reflect.Field;
import net.minecraft.client.gui.GuiGraphics;

/** Finds where Xaero's Minimap just drew the map. Its own frame leaves nine of its pixels free on each side. */
public final class MapRing {
    private static Field x, y, w;
    private static boolean broken;

    private MapRing() {}

    public static void draw(Object place, GuiGraphics g) {
        if (broken) return;
        try {
            if (w == null) {
                x = place.getClass().getField("x");
                y = place.getClass().getField("y");
                w = place.getClass().getField("w");
            }
            double gui = net.minecraft.client.Minecraft.getInstance().getWindow().getGuiScale();
            float width = w.getInt(place), edge = (float) (EDGE / gui);
            HudLook.ring(g, x.getInt(place) + width / 2, y.getInt(place) + width / 2, width / 2 - edge);
        } catch (ReflectiveOperationException e) {
            broken = true;
            com.mojang.logging.LogUtils.getLogger().warn("Can't find the minimap's place, so it stays without decoration", e);
        }
    }

    /** Screen pixels between the map's own box and the map. */
    private static final float EDGE = 18;
}
