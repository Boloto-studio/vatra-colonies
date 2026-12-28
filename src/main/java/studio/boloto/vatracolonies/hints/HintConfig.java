package studio.boloto.vatracolonies.hints;

import net.minecraftforge.common.ForgeConfigSpec;
import studio.boloto.vatracolonies.camera.CameraConfig;
import studio.boloto.vatracolonies.fighting.FightConfig;
import studio.boloto.vatracolonies.hud.HudConfig;
import studio.boloto.vatracolonies.menu.MenuConfig;
import studio.boloto.vatracolonies.menus.MenusConfig;
import studio.boloto.vatracolonies.report.ReportConfig;

/** config/vatracolonies-client.toml */
public final class HintConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.BooleanValue SHOW;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        SHOW = builder.comment("Explain a screen step by step the first time it opens. The \"?\" button works either way.").define("showScreenHints", true);
        MenuConfig.define(builder);
        ReportConfig.define(builder);
        CameraConfig.define(builder);
        FightConfig.defineClient(builder);
        HudConfig.define(builder);
        MenusConfig.define(builder);
        studio.boloto.vatracolonies.citizens.CitizenMoves.define(builder);
        SPEC = builder.build();
    }

    private HintConfig() {}
}
