package studio.boloto.vatracolonies.hud;

import net.minecraft.client.Minecraft;
import net.minecraftforge.common.ForgeConfigSpec;
import studio.boloto.vatracolonies.hints.HintConfig;

/** The [hud] part of config/vatracolonies-client.toml. Changes to the file are picked up while the game runs. */
public final class HudConfig {
    private static ForgeConfigSpec.BooleanValue newHud, lessMotion, barNumbers;
    private static ForgeConfigSpec.IntValue effectsTop, panelSize;

    private HudConfig() {}

    public static void define(ForgeConfigSpec.Builder builder) {
        builder.push("hud");
        newHud = builder.comment("Vatra's own health, stamina, mana and hunger display. Off: Minecraft's and the other mods' own pieces.").define("newHud", true);
        lessMotion = builder.comment("No shaking, flickering, pulsing or red flash around the screen.").define("lessMotion", false);
        effectsTop = builder.comment("How far from the top the column of potion effects starts. The default leaves room for the minimap and the text under it. Counted at interface size 3, because the minimap keeps its size when the interface grows or shrinks.").defineInRange("effectsTop", 122, 0, 1000);
        panelSize = builder.comment("Size of the portrait and its bars, and of the small ones under it, in percent of the interface. Rounded to the nearest size with even pixels: 75 is two thirds at interface size 3.").defineInRange("panelSize", 75, 25, 200);
        barNumbers = builder.comment("Small numbers on the stamina, mana and hunger bars.").define("barNumbers", true);
        builder.pop();
    }

    public static boolean on() {
        return HintConfig.SPEC.isLoaded() && newHud.get();
    }

    public static boolean calm() {
        return HintConfig.SPEC.isLoaded() && lessMotion.get();
    }

    static boolean barNumbers() {
        return HintConfig.SPEC.isLoaded() && barNumbers.get();
    }

    /** For the settings screen. */
    public static ForgeConfigSpec.BooleanValue newHud() {
        return newHud;
    }

    public static ForgeConfigSpec.BooleanValue lessMotion() {
        return lessMotion;
    }

    public static ForgeConfigSpec.IntValue effectsStart() {
        return effectsTop;
    }

    static int effectsTop() {
        return (int) Math.round(effectsTop.get() * 3 / Minecraft.getInstance().getWindow().getGuiScale());
    }

    /** How much to scale the top left corner, so that every drawn pixel covers a whole number of screen pixels. */
    static float panelScale() {
        double gui = Minecraft.getInstance().getWindow().getGuiScale();
        return (float) (Math.max(1, Math.round(gui * panelSize.get() / 100 - .01)) / gui);
    }
}
