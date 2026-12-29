package studio.boloto.vatracolonies.world;

import net.minecraftforge.common.ForgeConfigSpec;

/** serverconfig/vatracolonies-server.toml in each world; new worlds copy it from the pack's defaultconfigs. Players get the server's values. */
public final class WorldConfig {
    public static final ForgeConfigSpec SPEC;

    static final ForgeConfigSpec.BooleanValue FINITE_SPAWNERS, SPAWNERS_IGNORE_LIGHT, NO_ENDLESS_WATER;
    static final ForgeConfigSpec.IntValue SPAWNS_MIN, SPAWNS_MAX;
    static final ForgeConfigSpec.DoubleValue SPAWNER_HARDNESS;
    static final ForgeConfigSpec.DoubleValue HARDNESS_PER_LOG, HARDNESS_BY_WIDTH, TREE_HARDNESS_MAX;
    static final ForgeConfigSpec.BooleanValue GUARD_CHESTS;
    static final ForgeConfigSpec.IntValue WARN_AT, ANGRY_AT, FORGET_MINUTES, EXTRA_GUARDS;

    static {
        final ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        builder.push("spawners");
        FINITE_SPAWNERS = builder.comment("Every monster spawner makes a limited number of creatures and then goes out.",
                "One with the tag {VatraEndless:1b} is left as in vanilla.").define("finite", true);
        SPAWNS_MIN = builder.comment("Creatures per spawner. Each spawner picks a number between these two and keeps it.").defineInRange("creaturesMin", 24, 1, 10000);
        SPAWNS_MAX = builder.defineInRange("creaturesMax", 40, 1, 10000);
        SPAWNERS_IGNORE_LIGHT = builder.comment("Torches don't stop a spawner.").define("ignoreLight", true);
        SPAWNER_HARDNESS = builder.comment("How hard a burning spawner is to break. Vanilla is 5, obsidian is 50.").defineInRange("hardness", 50.0, 5, 1000);
        builder.pop().push("trees");
        HARDNESS_PER_LOG = builder.comment("Extra time for players to fell a big dynamic tree: hardness per log that falls. 0 switches it off.",
                "Seconds = hardness x 1.5 / axe speed (stone 4, iron 6, diamond 8). Citizens and machines are not affected.").defineInRange("hardnessPerLog", 0.48, 0, 10);
        HARDNESS_BY_WIDTH = builder.comment("Extra time for trunks thicker than a block: hardness = this x half the trunk's width x half the trunk's width, in pixels (16 to a block).",
                "0.25 gives 49 for a trunk of 1.75 blocks and 144 for one of 3 blocks. The larger of the two rules counts. 0 switches it off.").defineInRange("hardnessByWidth", 0.25, 0, 10);
        TREE_HARDNESS_MAX = builder.comment("The hardest a tree can get.").defineInRange("maxHardness", 160.0, 1, 10000);
        builder.pop().push("water");
        NO_ENDLESS_WATER = builder.comment("Two water sources don't make a third. Sets the game rule waterSourceConversion at every start.").define("noEndlessWater", true);
        builder.pop().push("villages");
        GUARD_CHESTS = builder.comment("Villagers notice when a player empties their chests.").define("guardChests", true);
        WARN_AT = builder.comment("Things taken before the warning. Up to 4 of the same item count as one thing.").defineInRange("warnAfter", 5, 1, 1000);
        ANGRY_AT = builder.comment("Things taken before the village's guards attack.").defineInRange("angryAfter", 10, 1, 1000);
        FORGET_MINUTES = builder.comment("Minutes of play until the village forgets one thing.").defineInRange("forgetMinutes", 10, 1, 10000);
        EXTRA_GUARDS = builder.comment("When a village gets angry and has fewer guards nearby than this, more come running. Needs Villager Recruits. 0 = off.")
                .defineInRange("guardsWhenAngry", 4, 0, 12);
        builder.pop();
        SPEC = builder.build();
    }

    private WorldConfig() {}
}
