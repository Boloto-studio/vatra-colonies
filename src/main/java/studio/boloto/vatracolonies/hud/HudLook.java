package studio.boloto.vatracolonies.hud;

import java.util.Map;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import studio.boloto.vatracolonies.Network;
import studio.boloto.vatracolonies.VatraColonies;
import studio.boloto.vatracolonies.client.TitleNames;
import studio.boloto.vatracolonies.skills.Looks;

/**
 * How the HUD is decorated. It follows the player's title, unless an admin or a story gave them a look of its own.
 *
 * <p>A look is four pictures, textures/gui/hud/look/NAME_*.png, drawn over the bars, which stay where they are: "block" is the frame
 * and everything around the bars (212x100, the frame's corner at 8, 8), "tip" sits at the end of the health bar and moves with it
 * (32x28), "ring" goes round the minimap (200x200, the map's edge 68 from the middle) and "bar" on both ends of the hotbar (250x40).
 */
final class HudLook {
    private static final int[] BRONZE = Paint.Z.clone(), FIRE = {0x5C1710, 0xA3341C, 0xD4662C, 0xEE9E48, 0xFFD488, 0xFFF3D4};
    private static final HudLook PLAIN = new HudLook("common", BRONZE, FIRE);
    private static final Map<String, HudLook> ALL = Map.of(
            "kozak", new HudLook("kozak", new int[]{0x150B07, 0x2A1408, 0x6B4312, 0x9C6A1E, 0xCE9630, 0xF0C25A, 0xFFE9A8}, FIRE),
            "plastun", new HudLook("plastun", new int[]{0x120D08, 0x1E2A17, 0x3A3A20, 0x5A4A26, 0x7E6A34, 0xA89050, 0xD8C48A}, FIRE),
            "hutsul", new HudLook("hutsul", new int[]{0x160E06, 0x3A2410, 0x6A4418, 0x96702A, 0xBE9438, 0xE2C05E, 0xFBEAA0}, FIRE),
            "molfar", new HudLook("molfar", new int[]{0x17120A, 0x2A2215, 0x4B3F27, 0x74633D, 0xA08C5A, 0xCDBB86, 0xF3E8C2}, new int[]{0x123A3C, 0x1E6A66, 0x3AA092, 0x7FD2B4, 0xD2F5D6, 0xFFFFFF}),
            "maister", new HudLook("maister", new int[]{0x0F1114, 0x1C2228, 0x3B2F1A, 0x66502A, 0x93733C, 0xC09C5A, 0xEBD39A}, FIRE));
    private static HudLook shown = PLAIN;

    private final String name;
    private final int[] metal, fire;

    private HudLook(String name, int[] metal, int[] fire) {
        this.name = name;
        this.metal = metal;
        this.fire = fire;
    }

    /** Also colours the metal edges of every other piece of the HUD to match. */
    static HudLook now() {
        Network.TitleList own = TitleNames.own();
        HudLook look = ALL.getOrDefault(own.look().isEmpty() ? Looks.of(own.chosen()) : own.look(), PLAIN);
        if (look != shown) {
            shown = look;
            System.arraycopy(look.metal, 0, Paint.Z, 0, look.metal.length);
        }
        return look;
    }

    boolean plain() {
        return this == PLAIN;
    }

    ResourceLocation picture(String piece) {
        return new ResourceLocation(VatraColonies.MOD_ID, "textures/gui/hud/look/" + name + "_" + piece + ".png");
    }

    /** A picture of another piece of the HUD that comes in every look. */
    ResourceLocation picture(String folder, String end) {
        return new ResourceLocation(VatraColonies.MOD_ID, "textures/gui/hud/" + folder + name + end + ".png");
    }

    /** @param c a letter of the drawn fire, from 'e' at the edge to 'W' in the middle */
    int flame(char c) {
        return fire["eEFGHW".indexOf(c)];
    }

    /** Where the frame's corner goes. Ornaments stick out on the left and on top. */
    int x() {
        return plain() ? 4 : 10;
    }

    int y() {
        return plain() ? 2 : 9;
    }

    /** Round the minimap, whose middle and radius are given in interface pixels. */
    static void ring(GuiGraphics g, float x, float y, float radius) {
        HudLook look = now();
        if (look.plain() || !VatraHud.on()) return;
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(radius / 68, radius / 68, 1);
        com.mojang.blaze3d.systems.RenderSystem.enableBlend();
        com.mojang.blaze3d.systems.RenderSystem.defaultBlendFunc();
        g.blit(look.picture("ring"), -100, -100, 0, 0, 200, 200, 200, 200);
        g.pose().popPose();
    }
}
