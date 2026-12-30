package studio.boloto.vatracolonies.menus;

import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.Minecraft;

/**
 * What "Automatic" means for the interface size. Minecraft takes the largest size that still leaves 320 by 240 units, which is too big for our menus and
 * the HUD. This one gives every screen about the look of size 3 on a full HD one: 3 there, 4 on 2560x1440 and on square laptops with a 2K screen, 6 in 4K.
 * Very wide screens go by their height.
 */
public final class AutoSize {
    /** The interface that should fit: as high as our menus, and somewhat narrower than them, because they can shrink a little and squarer screens can't have both. */
    private static final double HIGH = Fit.H, WIDE = 560;

    /** Ask Window.calculateScale for this to hear the largest size that still works. */
    public static final int LARGEST = Integer.MAX_VALUE;

    private AutoSize() {}

    public static int of(int width, int height, boolean evenOnly) {
        int size = Math.max(1, (int) Math.round(Math.min(height / HIGH, width / WIDE)));
        return evenOnly && size % 2 != 0 ? size + 1 : size;
    }

    static int of(Window window) {
        return of(window.getWidth(), window.getHeight(), Minecraft.getInstance().isEnforceUnicode());
    }

    /** The size in use for a value of the setting, where 0 is automatic. */
    static int used(int setting) {
        Minecraft minecraft = Minecraft.getInstance();
        return setting == 0 ? of(minecraft.getWindow()) : minecraft.getWindow().calculateScale(setting, minecraft.isEnforceUnicode());
    }
}
