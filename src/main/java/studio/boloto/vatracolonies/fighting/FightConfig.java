package studio.boloto.vatracolonies.fighting;

import net.minecraftforge.common.ForgeConfigSpec;
import studio.boloto.vatracolonies.hints.HintConfig;

/** config/vatracolonies-common.toml (rules, the server's copy counts) and the [fighting] part of vatracolonies-client.toml. */
public final class FightConfig {
    public static final ForgeConfigSpec SPEC;
    private static final ForgeConfigSpec.IntValue SPRINT_SECONDS;
    private static final ForgeConfigSpec.DoubleValue JUMP_COST, SPRINT_AGAIN, REST_SECONDS;
    private static final ForgeConfigSpec.BooleanValue AXES_NEED_BATTLE;
    private static ForgeConfigSpec.BooleanValue autoBattle;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        builder.push("stamina");
        SPRINT_SECONDS = builder.comment("How many seconds a player with normal stamina can sprint without a break. More stamina lasts longer. 0 = sprinting is free.")
                .defineInRange("sprintSeconds", 15, 0, 3600);
        SPRINT_AGAIN = builder.comment("After running out: the share of full stamina needed before sprinting again.").defineInRange("sprintAgainAt", .5, 0, 1);
        REST_SECONDS = builder.comment("How long after sprinting stamina starts to come back, in seconds.").defineInRange("restSeconds", 1.0, 0, 60);
        JUMP_COST = builder.comment("Stamina for one jump, as a share of a normal player's full stamina. A tired player can still jump. 0 = free.")
                .defineInRange("jumpCost", .05, 0, 1);
        builder.pop().push("axes");
        AXES_NEED_BATTLE = builder.comment("Axes that chop wood only hurt creatures in battle mode.").define("onlyInBattleMode", true);
        builder.pop();
        SPEC = builder.build();
    }

    private FightConfig() {}

    public static void defineClient(ForgeConfigSpec.Builder builder) {
        builder.push("fighting");
        autoBattle = builder.comment("Battle mode turns on when a weapon is in the hand and off for anything else. Axes never turn it on.",
                "Items in Epic Fight's battle_autoswitch_items count as weapons too. Its mining_autoswitch_items is not used while this is on.").define("autoBattleMode", true);
        builder.pop();
    }

    public static boolean autoBattle() {
        return HintConfig.SPEC.isLoaded() && autoBattle.get();
    }

    /** For the settings screen. */
    public static ForgeConfigSpec.BooleanValue autoBattleMode() {
        return autoBattle;
    }

    static int sprintTicks() {
        return SPRINT_SECONDS.get() * 20;
    }

    static double jumpCost() {
        return JUMP_COST.get();
    }

    static double sprintAgain() {
        return SPRINT_AGAIN.get();
    }

    static int restTicks() {
        return (int) (REST_SECONDS.get() * 20);
    }

    static boolean axesNeedBattle() {
        return AXES_NEED_BATTLE.get();
    }
}
