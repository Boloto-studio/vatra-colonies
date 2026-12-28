package studio.boloto.vatracolonies.menus;

import net.minecraftforge.common.ForgeConfigSpec;

/** The [menus] part of config/vatracolonies-client.toml: every replaced screen can be given back to the game (and to FancyMenu). */
public final class MenusConfig {
    static ForgeConfigSpec.BooleanValue pause;

    private MenusConfig() {}

    public static void define(ForgeConfigSpec.Builder builder) {
        builder.push("menus");
        pause = builder.comment("Vatra's own pause menu, with the character, the paths and buttons for the pack's screens. Off: the usual one.").define("newPauseMenu", true);
        builder.pop();
    }
}
