package studio.boloto.vatracolonies.citizens;

import net.minecraftforge.common.ForgeConfigSpec;

/** Apart from {@link CitizenMoves}, because servers read the settings too and have none of the drawing classes. */
public final class MovesConfig {
    static ForgeConfigSpec.BooleanValue on;

    private MovesConfig() {}

    public static void define(ForgeConfigSpec.Builder builder) {
        builder.push("citizens");
        on = builder.comment("Livelier movement for the citizens of cities. Only changes how they look, and only for you.").define("livelyMovement", true);
        builder.pop();
    }
}
