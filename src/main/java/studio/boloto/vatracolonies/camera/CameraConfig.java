package studio.boloto.vatracolonies.camera;

import net.minecraftforge.common.ForgeConfigSpec;
import studio.boloto.vatracolonies.hints.HintConfig;

/** The [camera] part of config/vatracolonies-client.toml. */
public final class CameraConfig {
    public static ForgeConfigSpec.BooleanValue free, smooth, skipFront, startBehind;
    public static ForgeConfigSpec.IntValue turnSpeed, faceTicks, followYaw;

    private CameraConfig() {}

    static boolean on(ForgeConfigSpec.BooleanValue setting) {
        return HintConfig.SPEC.isLoaded() && setting.get();
    }

    public static void define(ForgeConfigSpec.Builder builder) {
        builder.push("camera");
        free = builder.comment("In third person the mouse turns the camera around the character, who turns where they walk.").define("freeCamera", true);
        turnSpeed = builder.comment("How fast the character turns where they walk, in percent of the way per tick.").defineInRange("turnSpeed", 50, 10, 100);
        faceTicks = builder.comment("How long the character keeps facing where the camera looks after an attack, a block or a click, in ticks (20 = one second).").defineInRange("faceTicks", 40, 5, 200);
        followYaw = builder.comment("How far a standing character looks along with the camera, in degrees.").defineInRange("followYaw", 45, 0, 90);
        smooth = builder.comment("The camera slides between first and third person instead of jumping.").define("smoothViewChange", true);
        skipFront = builder.comment("The view key only switches between first and third person. With a camera that goes all the way round, the front view isn't needed.").define("skipFrontView", true);
        startBehind = builder.comment("Worlds start in third person.").define("startInThirdPerson", false);
        builder.pop();
    }
}
