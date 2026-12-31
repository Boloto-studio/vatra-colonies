package studio.boloto.vatracolonies.world;

import net.minecraftforge.common.ForgeConfigSpec;

/** serverconfig/vatracolonies-server.toml in each world; new worlds copy it from the pack's defaultconfigs. Players get the server's values. */
public final class WorldConfig {
    public static final ForgeConfigSpec SPEC;

    static final ForgeConfigSpec.BooleanValue FINITE_SPAWNERS, SPAWNERS_IGNORE_LIGHT, NO_ENDLESS_WATER, SOLDIERS_LOAD_NO_LAND;
    static final ForgeConfigSpec.IntValue WAVES_MIN, WAVES_MAX;
    static final ForgeConfigSpec.DoubleValue SPAWNER_HARDNESS;
    static final ForgeConfigSpec.DoubleValue HARDNESS_PER_LOG, HARDNESS_BY_WIDTH, TREE_HARDNESS_MAX;
    static final ForgeConfigSpec.BooleanValue GUARD_CHESTS;
    /** Of a city's adults, how many go to the tavern in the evening. */
    public static final ForgeConfigSpec.DoubleValue TAVERN_SHARE;
    public static final ForgeConfigSpec.BooleanValue BATTLE_MUSIC;
    public static final ForgeConfigSpec.IntValue BATTLE_ENEMIES, BATTLE_RANGE, BATTLE_STRONG_HEALTH, BATTLE_BOSS_HEALTH, BATTLE_SOLDIERS, BATTLE_LONG_SECONDS, BATTLE_CALM_SECONDS;
    static final ForgeConfigSpec.IntValue WARN_AT, ANGRY_AT, FORGET_MINUTES, EXTRA_GUARDS;

    static {
        final ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        builder.push("spawners");
        FINITE_SPAWNERS = builder.comment("Every monster spawner sends a limited number of waves and then breaks by itself.",
                "One with the tag {VatraEndless:1b} is left as in vanilla.").define("finite", true);
        WAVES_MIN = builder.comment("Waves per spawner, up to 4 creatures each. Each spawner picks a number between these two and keeps it.").defineInRange("wavesMin", 5, 1, 10000);
        WAVES_MAX = builder.defineInRange("wavesMax", 7, 1, 10000);
        SPAWNERS_IGNORE_LIGHT = builder.comment("Torches don't stop a spawner.").define("ignoreLight", true);
        SPAWNER_HARDNESS = builder.comment("How hard a spawner is to break. Vanilla is 5, obsidian is 50.").defineInRange("spawnerHardness", 25.0, 5, 1000);
        builder.pop().push("trees");
        HARDNESS_PER_LOG = builder.comment("Extra time for players to fell a big dynamic tree: hardness per log that falls. 0 switches it off.",
                "Seconds = hardness x 1.5 / axe speed (stone 4, iron 6, diamond 8). Citizens and machines are not affected.").defineInRange("hardnessPerLog", 0.48, 0, 10);
        HARDNESS_BY_WIDTH = builder.comment("Extra time for trunks thicker than a block: hardness = this x (half the trunk's width squared - 64), in pixels (16 to a block).",
                "1.82 gives 240 for a giant fir of 1.75 blocks, a minute with an iron axe. The larger of the two rules counts. 0 switches it off.").defineInRange("thickTrunks", 1.82, 0, 100);
        TREE_HARDNESS_MAX = builder.comment("The hardest a tree can get. 360 is a minute and a half with an iron axe.").defineInRange("hardestTree", 360.0, 1, 10000);
        builder.pop().push("water");
        NO_ENDLESS_WATER = builder.comment("Two water sources don't make a third. Sets the game rule waterSourceConversion at every start.").define("noEndlessWater", true);
        SOLDIERS_LOAD_NO_LAND = builder.comment("Soldiers and workers never keep land loaded when no player is near. Sets RecruitsChunkLoading of Villager Recruits to false at every start.").define("soldiersLoadNoLand", true);
        builder.pop().push("villages");
        GUARD_CHESTS = builder.comment("Villagers notice when a player empties their chests.").define("guardChests", true);
        WARN_AT = builder.comment("Things taken before the warning. Up to 4 of the same item count as one thing.").defineInRange("warnAfter", 5, 1, 1000);
        ANGRY_AT = builder.comment("Things taken before the village's guards attack.").defineInRange("angryAfter", 10, 1, 1000);
        FORGET_MINUTES = builder.comment("Minutes of play until the village forgets one thing.").defineInRange("forgetMinutes", 10, 1, 10000);
        EXTRA_GUARDS = builder.comment("When a village gets angry and has fewer guards nearby than this, more come running. Needs Villager Recruits. 0 = off.")
                .defineInRange("guardsWhenAngry", 4, 0, 12);
        builder.pop().push("cities");
        TAVERN_SHARE = builder.comment("The share of a city's adults who spend the evening in the tavern, never more than it has seats. 0 = off.").defineInRange("tavernEvenings", 0.33, 0, 1);
        builder.pop().push("battleMusic");
        BATTLE_MUSIC = builder.comment("Battle music starts in big or long fights, boss fights, raids, sieges, duels and sea battles.").define("on", true);
        BATTLE_ENEMIES = builder.comment("This many enemies going after you, your people or your animals start it.").defineInRange("enemies", 5, 1, 100);
        BATTLE_RANGE = builder.comment("How near they have to be, in blocks.").defineInRange("range", 24, 4, 48);
        BATTLE_STRONG_HEALTH = builder.comment("One enemy with this much health is enough. A zombie has 20.").defineInRange("strongEnemyHealth", 80, 20, 10000);
        BATTLE_BOSS_HEALTH = builder.comment("An enemy with this much health counts as a boss. Creatures that mods mark as bosses always do.").defineInRange("bossHealth", 200, 20, 10000);
        BATTLE_SOLDIERS = builder.comment("This many of your soldiers fighting near you start it.").defineInRange("soldiers", 2, 1, 100);
        BATTLE_LONG_SECONDS = builder.comment("A fight with fewer enemies starts it after this many seconds.").defineInRange("longFightSeconds", 15, 1, 600);
        BATTLE_CALM_SECONDS = builder.comment("Seconds after a battle until the music fades out.").defineInRange("calmSeconds", 8, 1, 120);
        builder.pop();
        SPEC = builder.build();
    }

    private WorldConfig() {}
}
