package studio.boloto.vatracolonies.menu;

/**
 * A menu scene, read from {@code assets/vatracolonies/menu_scene/<name>.json}. Positions are in blocks inside the building plan;
 * its bottom layer is the ground, so everything stands at y = 1.
 */
final class SceneFile {
    static final class Placed {
        int[] at;
        String block;
    }

    /** "mod id:path inside the mod's jar", a .blueprint (Structurize) or .nbt (vanilla structure) file. */
    String structure;
    int[][] remove = {};
    Placed[] add = {};

    float[] fire;
    /** The camper's feet, the way it sits (degrees, 0 is south, 90 east) and the stump behind it. */
    float[] camper;
    float facing;
    String stump = "minecraft:spruce_log";
    float stumpWidth = 0.6f, stumpHeight = 0.25f;
    /** Points to walk through when leaving. */
    float[][] walk;
    String stick = "minecraft:stick", blade = "minecraft:iron_sword";

    float[] eye, look;
    float fov = 40;

    /** Grass around the building plan, this many blocks from its middle. */
    int ground = 20;
    int trees = 24;
    float[] treesFrom = {9, 19};
    long seed = 7;
}
