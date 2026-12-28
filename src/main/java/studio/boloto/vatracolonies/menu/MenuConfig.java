package studio.boloto.vatracolonies.menu;

import net.minecraftforge.common.ForgeConfigSpec;
import studio.boloto.vatracolonies.hints.HintConfig;

/** The [livingMenu] part of config/vatracolonies-client.toml. Changes to the file are picked up while the game runs. */
public final class MenuConfig {
    public static ForgeConfigSpec.BooleanValue enabled, walkOff;
    static ForgeConfigSpec.BooleanValue testKeys, skinUploadTest;

    private MenuConfig() {}

    /** A setting, or false while the file isn't loaded, as reading it then would crash the menu. */
    static boolean on(ForgeConfigSpec.BooleanValue setting) {
        return HintConfig.SPEC.isLoaded() && setting.get();
    }

    public static void define(ForgeConfigSpec.Builder builder) {
        builder.push("livingMenu");
        enabled = builder.comment("Show a campsite with the player's character behind the title screen, instead of the panorama.").define("enabled", false);
        walkOff = builder.comment("The character gets up and walks off before a world or server loads. Takes about 3 seconds; any key or click skips it.").define("walkOff", true);
        testKeys = builder.comment("For testing, on the title screen: W walks off and comes back, L looks at itself, J plays what joining a world does without joining.").define("testKeys", false);
        skinUploadTest = builder.comment("For testing the skin screen: \"Yes\" sends nothing and pretends that it worked.").define("skinUploadTest", false);
        builder.pop();
    }
}
