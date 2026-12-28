package studio.boloto.vatracolonies.menus;

import net.minecraftforge.common.ForgeConfigSpec;

/** The [menus] part of config/vatracolonies-client.toml: every replaced screen can be given back to the game (and to FancyMenu). */
public final class MenusConfig {
    static ForgeConfigSpec.BooleanValue pause, settings, main, biggerText;

    private MenusConfig() {}

    public static void define(ForgeConfigSpec.Builder builder) {
        builder.push("menus");
        pause = builder.comment("Vatra's own pause menu, with the character, the paths and buttons for the pack's screens. Off: the usual one.").define("newPauseMenu", true);
        settings = builder.comment("Vatra's own settings screen, with everything in plain words. Off: the usual one.").define("newSettings", true);
        main = builder.comment("Vatra's own main menu, with the boards on ropes. Off: the usual one with its FancyMenu layout.").define("newMainMenu", true);
        biggerText = builder.comment("Set by \"Bigger text\" in the settings: menus are one size bigger than the player chose.").define("biggerText", false);
        builder.pop();
    }
}
