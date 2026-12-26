package studio.boloto.vatracolonies.client;

import java.util.Set;

/**
 * Epic Fight animates these creatures itself. Fresh Animations' models and textures for them (which leave the eyes off,
 * as its own model adds them back) must not be used, so the game is told that pack doesn't have those files.
 * The pack itself stays unchanged: its terms don't allow sharing an edited copy.
 */
public final class FightersKeepLooks {
    private static final Set<String> MODELS = Set.of("cave_spider", "creeper", "creeper_charge", "drowned", "drowned_outer", "enderman", "evoker",
            "giant", "head_creeper", "head_piglin", "head_zombie", "hoglin", "husk", "iron_golem", "piglin", "piglin_brute", "pillager", "ravager",
            "skeleton", "spider", "stray", "stray_outer", "vex", "vindicator", "witch", "wither_skeleton", "zoglin", "zombie", "zombie_villager",
            "zombified_piglin");
    private static final String CEM = "optifine/cem/", TEXTURES = "textures/entity/";
    private static final Set<String> TEXTURE_FOLDERS = Set.of("creeper", "enderman", "hoglin", "illager", "iron_golem", "piglin", "skeleton", "spider",
            "zombie", "zombie_villager");

    private FightersKeepLooks() {}

    public static boolean hides(String pack, String namespace, String path) {
        if (!pack.contains("FreshAnimations") || !namespace.equals("minecraft")) return false;
        if (path.startsWith(CEM)) {
            int dot = path.lastIndexOf('.');
            return dot > 0 && MODELS.contains(path.substring(CEM.length(), dot));
        }
        if (!path.startsWith(TEXTURES)) return false;
        String rest = path.substring(TEXTURES.length());
        if (rest.equals("witch.png")) return true;
        int slash = rest.indexOf('/');
        return slash > 0 && TEXTURE_FOLDERS.contains(rest.substring(0, slash)) && !rest.startsWith("illager/illusioner");
    }
}
