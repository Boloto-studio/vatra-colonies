package studio.boloto.vatracolonies.fighting;

import net.minecraftforge.common.ForgeConfigSpec;
import studio.boloto.vatracolonies.hints.HintConfig;

/** config/vatracolonies-common.toml (rules, the server's copy counts) and the [fighting] part of vatracolonies-client.toml. */
public final class FightConfig {
    public static final ForgeConfigSpec SPEC;
    private static final ForgeConfigSpec.IntValue SPRINT_SECONDS;
    private static final ForgeConfigSpec.DoubleValue JUMP_COST, SPRINT_START, SPRINT_AGAIN, REST_SECONDS;
    private static final ForgeConfigSpec.BooleanValue AXES_NEED_BATTLE, WEAPONS_NEED_BATTLE;
    private static ForgeConfigSpec.BooleanValue autoBattle;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        builder.push("stamina");
        SPRINT_SECONDS = builder.comment("How many seconds a player with normal stamina can sprint without a break, after the cost of starting. Costs are fixed amounts, so more stamina lasts longer. 0 = sprinting is free.")
                .defineInRange("sprintSeconds", 15, 0, 3600);
        SPRINT_START = builder.comment("Stamina to start a sprint, as a share of a normal player's full stamina.").defineInRange("sprintStartCost", .15, 0, .9);
        SPRINT_AGAIN = builder.comment("After running out: the share of full stamina needed before sprinting again.").defineInRange("sprintAgainAt", .5, 0, 1);
        REST_SECONDS = builder.comment("How long after a sprint or jump stamina starts to come back, in seconds.").defineInRange("restSeconds", 3.0, 0, 60);
        JUMP_COST = builder.comment("Stamina for one jump, as a share of a normal player's full stamina. A tired player can still jump. 0 = free.")
                .defineInRange("jumpCost", .15, 0, 1);
        builder.pop().push("axes");
        AXES_NEED_BATTLE = builder.comment("Axes that chop wood only hurt creatures in battle mode.").define("onlyInBattleMode", true);
        builder.pop().push("weapons");
        WEAPONS_NEED_BATTLE = builder.comment("Weapons can't be used outside battle mode: it can't be switched off while one is in the hand.").define("alwaysInBattleMode", true);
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

    static double startCost() {
        return SPRINT_START.get();
    }

    static double sprintAgain() {
        return SPRINT_AGAIN.get();
    }

    static int restTicks() {
        return (int) (REST_SECONDS.get() * 20);
    }

    public static boolean weaponsNeedBattle() {
        return SPEC.isLoaded() && WEAPONS_NEED_BATTLE.get();
    }

    static boolean axesNeedBattle() {
        return AXES_NEED_BATTLE.get();
    }
}
