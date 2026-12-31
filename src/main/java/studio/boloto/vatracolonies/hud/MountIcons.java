package studio.boloto.vatracolonies.hud;

import com.github.alexthe666.iceandfire.entity.EntityDragonBase;
import com.github.alexthe666.iceandfire.enums.EnumDragonTextures;
import com.mojang.blaze3d.platform.NativeImage;
import java.awt.Color;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Every mount's own head for the HUD, drawn by us pixel by pixel. Where a creature comes in several colours, the head takes the colour of
 * its coat from its texture. A mount that isn't listed shows the general paw.
 */
final class MountIcons {
    private static final HudIcons.Icon DONKEY = HudIcons.icon(
            "....mm...mm.....", "...mMMm.mMMm....", "...mMqm.mMqm....", "...mMqm.mMqm....",
            "...mMMmmmMMm....", "....mMMMMMMm....", "...mMMMMMMMMm...", "...qMMMKMMMMMm..",
            "..qqMMMMMMMMMMm.", "..qMMMMMMMMMWWWm", ".qqMMMMMMMMWWqWm", ".qMMMMMm.mmWWWm.",
            ".qMMMMm....mmm..", "qqMMMMm.........", "qMMMMMMm........", "mmmmmmmmm.......");
    private static final HudIcons.Icon CAMEL = HudIcons.icon(
            ".......mm.......", ".....mmMMmm.....", "....mMMMMMMmm...", "...mqmMMKMMMMmm.",
            "....mMMMMMMMMMMm", "....mMMMMMMMMqMm", "....mMMMmMMMMMMm", "...mMMMm.mmmmmm.",
            "...mMMm.........", "...mMMm.........", "..mMMMm.........", "..mMMMm.........",
            "..mMMMMm........", "..mMMMMMm.......", "..mMMMMMMMmm....", "..mmmmmmmmmmm...");
    private static final HudIcons.Icon LLAMA = HudIcons.icon(
            ".....mm..mm.....", "....mMMm.mMm....", "....mMqm.mMm....", "....mMMmmMMm....",
            "...mMMMMMMMm....", "...mMMMKMMMMmm..", "...mMMMMMMMWWWm.", "...mMMMMMMWWWqm.",
            "...mMMMMMMWWWWm.", "...mMMMMMMmmmm..", "...mMMMMMm......", "..mMMMMMMm......",
            "..mMMMMMMm......", "..mMMMMMMm......", ".mMMMMMMMMm.....", ".mmmmmmmmmm.....");
    private static final HudIcons.Icon PIG = HudIcons.icon(
            "................", "..mm........mm..", ".mMMmmmmmmmmMMm.", ".mqMMMMMMMMMMqm.",
            "..mMMMMMMMMMMm..", "..mMMMMMMMMMMm..", "..mWKMMMMMMKWm..", "..mMMMMMMMMMMm..",
            "..mMMHHHHHHMMm..", "..mMHHHHHHHHMm..", "..mMHrHHHHrHMm..", "..mMHrHHHHrHMm..",
            "..mMMHHHHHHMMm..", "...mMMMMMMMMm...", "....mmmmmmmm....", "................");
    private static final HudIcons.Icon STRIDER = HudIcons.icon(
            "..w.w.w..w.w.w..", "...w.w....w.w...", "..mmmmmmmmmmmm..", ".mMMMMMMMMMMMMm.",
            ".mMMMMMMMMMMMMm.", "wmMWKMMMMMMKWMmw", ".mMWWMMMMMMWWMm.", "wmMMMMMMMMMMMMmw",
            ".mMMMMMMMMMMMMm.", "wmMqqqqqqqqqqMmw", ".mMMMMMMMMMMMMm.", ".mMMMMMMMMMMMMm.",
            "..mmmmmmmmmmmm..", "....mm....mm....", "....mm....mm....", "....qq....qq....");
    private static final HudIcons.Icon FIRE_DRAGON = HudIcons.icon(
            ".www............", "...www..........", ".w...wwm........", "..www.mMmm......",
            "....wwMMMMmm....", "...mMMMMMMMMmm..", "..mMMMMMOKMMMMm.", "..mMMMMMMMMMMMMm",
            ".mqMMMMMMMMMMMqM", ".mqMMMMMMWqWqWqW", "mqMMMMMMqq......", "mqMMMMMMMmWmWm..",
            "mqMMMMMMMMMMMm..", "mqMMMMm.mmmmm...", "mqMMMMMm........", "mmmmmmmmm.......");
    private static final HudIcons.Icon ICE_DRAGON = HudIcons.icon(
            ".C..C...........", ".CC.CC..C.......", "..CC.CC.CC......", "c..CCmMmmCm.....",
            "CCc.mMMMMMMmm...", ".CCmMMMMMMMMMmm.", "..mMMMMMWKMMMMMm", "C.mMMMMMMMMMMMMm",
            "CcqMMMMMMMMMMqMm", ".mqMMMMMMMMMMMMm", "cqMMMMMMqWqWqWm.", "CqMMMMMMMMMMMm..",
            "mqMMMMMMMMmmm...", "CqMMMMm.CC......", "mqMMMMMm........", "mmmmmmmmm.......");
    private static final HudIcons.Icon LIGHTNING_DRAGON = HudIcons.icon(
            ".PP...P.........", "..PP.PP...P.....", "P..PPP...PP.....", "PPP.PPmmPP......",
            "..PPPmMMMMmm....", "P..mMMMMMMMMmm..", ".PPMMMMMBKMMMMm.", "..mMMMMMMMMMMMMm",
            ".mqMMMMMMMMMMMqM", ".mqMMMMMMWqWqWqW", "mqMMMMMMqq......", "mqMMMMMMMmWmWm..",
            "mqMMMMMMMMMMMm..", "mqMMMMm.mmmmm...", "mqMMMMMm........", "mmmmmmmmm.......");
    private static final HudIcons.Icon HIPPOGRYPH = HudIcons.icon(
            "..m.............", "..mm..mmmm......", "...mmmMMMMmm....", ".m..mMMMMMMMm...",
            "..mmMMMMMMMMMm..", "..mMMMMMWKMMOOO.", ".m.mMMMMMMMOOOOO", "..mMMMMMMMMOOooO",
            "..mMMMMMMMMMoo.o", ".mqMMMMMMMMMm..o", ".mMqMMMMMMMm....", "mqMMqMMMMMm.....",
            "mMqMMMMMMMm.....", "mqMMqMMMMMMm....", "mMqMMqMMMMMm....", "mmmmmmmmmmmm....");
    private static final HudIcons.Icon AMPHITHERE = HudIcons.icon(
            "N...............", "nN..N...........", ".nN.nN.N........", "N.nNnNmmmm......",
            "nN.nmMMMMMmm....", ".nNmMMMMMMMMm...", "N.mMMMMMOKMMMmm.", "nNmMMMMMMMMMMMMm",
            ".nmMMMMMMMMMMqMm", "NnmMMMMMWMMMMMMm", "nNqMMMMmmmmWmmm.", ".nqMMMMm........",
            "N.qMMMMMm.......", "nNqMMMMMm.......", ".nqMMMMMMm......", "..mmmmmmmmm.....");
    private static final HudIcons.Icon HIPPOCAMPUS = HudIcons.icon(
            ".....mm.........", "...CCmMmmm......", "..CCcmMMMMm.....", ".CCcmMMMMMMm....",
            ".CcmMMMKMMMMm...", "CCcmMMMMMMMMMm..", "CcmMMMMMMMMMMMm.", "CCmMMMMMMMMMMqm.",
            ".CcMMMMMMMMMMMm.", "CCcMMMMm..mmmm..", "CcmMMMMm........", ".CcMMMMMm.......",
            "CCcMMMMMm.......", ".CcMMMMMMm......", "..cMMMMMMm......", "..mmmmmmmm......");
    private static final HudIcons.Icon DEATH_WORM = HudIcons.icon(
            "................", "......mmmmm.....", "....mmMMMMMmW...", "...mMMMMMMMMmW..",
            "..mMMqMMMMMWqqW.", "..mMMqMMqMWqqq..", ".mMMqMMMqMqqrqW.", ".mMMqMMqMMWqrr..",
            ".mMMqMMqMMqqrqW.", ".mMMqMMMqMWqqq..", "..mMMqMMqMMWqqW.", "..mMMqMMMMMMMW..",
            "...mMMqMMMMmW...", "....mMMMMMMm....", ".....mMMMMm.....", "......mmmm......");
    private static final HudIcons.Icon ELEPHANT = HudIcons.icon(
            "................", ".....mmmmmm.....", ".mmmmMMMMMMmm...", "mMMMMqMMMMMMMm..",
            "mMMMMMqMMMMMMMm.", "mMMMMMqMMKMMMMm.", "mMMMMMqMMMMMMMm.", "mMMMMMqMMMMMMMMm",
            "mMMMMMqMMMWMMMMm", ".mMMMqMMMWWqMMMm", "..mmmmMMWWmqMMm.", "......mmWw.mMMm.",
            "..........mqMMm.", "..........mMMMm.", "...........mMMMm", "............mmm.");
    private static final HudIcons.Icon BEAR = HudIcons.icon(
            "................", "..mmm.....mmm...", ".mMMMm...mMMMm..", ".mMqMmmmmmMqMm..",
            ".mMMMMMMMMMMMm..", "..mMMMMMMMMMm...", ".mMMMMMMMMMMMm..", ".mMMKMMMMMKMMm..",
            ".mMMMMMMMMMMMm..", ".mMMMwwwwwMMMm..", ".mMMwwKKKwwMMm..", ".mMMwwwKwwwMMm..",
            "..mMwwKKKwwMm...", "...mMwwwwwMm....", "....mmmmmmm.....", "................");
    private static final HudIcons.Icon CROCODILE = HudIcons.icon(
            "................", "................", "...mmm..........", "..mMKMmm........",
            ".mMMMMMMmm......", "mMMMMMMMMMmmmmm.", "mMMqMMMMMMMMMqMm", "mqMMqMMMMMMMMMMm",
            "mMMMMWmWmWmWmWm.", "mqMMqqqqqqqqqq..", "mMMMqWqWqWqWqWm.", "mMqMMMMMMMMMMMMm",
            ".mMMMqMMMMMmmmm.", "..mMMMMMMmm.....", "...mmmmmm.......", "................");
    private static final HudIcons.Icon KOMODO = HudIcons.icon(
            "................", "................", ".....mmmmm......", "...mmMMMMMmm....",
            "..mMMMMMMMMMmmm.", ".mMMqMMMWKMMMMMm", "mMMMMMMMMMMMMMqm", "mMqMMMMMMMMMMMMm",
            "mMMMqMMMqqqqqqm.", "mqMMMMMMMMMMmm..", "mMMMqMMmmmm.RR..", "mMqMMMMm......R.",
            "mMMMMMMMm....R..", "mqMMqMMMm.......", "mMMMMMMMMm......", "mmmmmmmmmm......");
    private static final HudIcons.Icon ENDERGRADE = HudIcons.icon(
            "................", "....mmmmmmm.....", "..mmMMMMMMMmm...", ".mMMMMMMMMMMMm..",
            ".mMMMMMMMMMMMMm.", "mMMMqMMMMMWKMMMm", "mMMMMMMMMMKKMMMm", "mMqMMMMMMMMMMMMm",
            "mMMMMMMMMMMMMMMm", ".mMMMqMMMMqqqMm.", ".mMMMMMMMMMMMMm.", "..mmMMMMMMMMmm..",
            "...mqmMmMqmMm...", "...m..m.m..m....", "..m..m...m..m...", "................");
    private static final HudIcons.Icon LAVIATHAN = HudIcons.icon(
            "................", "........mmmm....", "......mmMMMMm...", ".....mMOKMMMMm..",
            ".....mMMMMMMqMm.", "....mMMMMMMMMMMm", "....mMMMMMMMMMMm", "...mMMqqqqqqqqm.",
            "...mMMMMMMMmmm..", "...mMMMmmmm.....", "..mMOMm.........", "..mMMMm.........",
            "..mMOMm.........", ".mMMMMMm........", ".mMOMMOMm.......", ".mmmmmmmmm......");
    private static final HudIcons.Icon TUSKLIN = HudIcons.icon(
            "..qq.qq.........", ".qqqqqqqqmm.....", ".qqqqqqmMMMm....", "qqqqqmMMMMMMm...",
            ".qqqmMMMMMMMMm..", "qqqqMMMMKMMMMMm.", "qqqmMMMMMMMMMMMm", ".qqmMMMMMMMMMMqm",
            "qqqmMMMMMMMMMMMm", ".qqmMMMWWMMMMqMm", "qqqmMMMWMMMMMMm.", ".qqmMMMWWmmmmm..",
            "qqqqMMMMWWw.....", ".qqqmMMMm.......", ".qqqqmMMMm......", "..mmmmmmmm......");
    private static final HudIcons.Icon COSMAW = HudIcons.icon(
            "................", ".......mm.......", "......mMMm......", "...mmmmMMmmm....",
            ".mmMMMMMMMMMmm..", "mMMMBMMMMBMMMMm.", "mMMMMMMMMMMKMMMm", "mMBMMMBMMMMMMMMm",
            "mMMMMMMMMMMMMMqm", "mMMMBMMMMMMMMMMm", ".mMMMMMMMMWWWWm.", ".mMqMqMMMMMMMm..",
            "..mqMqMMmmmmm...", "..m.m.m.........", ".m.m..m.........", "................");

    /** @param colour  of the coat
     *  @param coats  it comes in more colours: the coat's colour is read from its texture, {@code colour} is for when that fails */
    private record Kind(HudIcons.Icon icon, int colour, boolean coats) {}

    record Picture(HudIcons.Icon icon, int colour) {}

    private static final boolean DRAGONS = ModList.get().isLoaded("iceandfire");
    private static final Picture PAW = new Picture(HudIcons.PAW, HudIcons.PLAIN);
    private static final Kind HORSE = new Kind(HudIcons.HORSE, 0xB98A5C, true);
    private static final Map<String, Kind> KINDS = Map.ofEntries(
            coats("minecraft:donkey", DONKEY, 0x8A7A6C), coats("minecraft:mule", DONKEY, 0x7A5236), Map.entry("minecraft:camel", new Kind(CAMEL, 0xC79A5C, false)),
            coats("minecraft:llama", LLAMA, 0xD6BB92), coats("minecraft:trader_llama", LLAMA, 0xD6BB92),
            one("minecraft:pig", PIG, 0xE59A94), one("minecraft:strider", STRIDER, 0xA04848),
            coats("iceandfire:fire_dragon", FIRE_DRAGON, 0xA83A2C), coats("iceandfire:ice_dragon", ICE_DRAGON, 0x9CC4DC),
            coats("iceandfire:lightning_dragon", LIGHTNING_DRAGON, 0x5058A8), coats("iceandfire:hippogryph", HIPPOGRYPH, 0x8A6A48),
            coats("iceandfire:amphithere", AMPHITHERE, 0x4F9A5C), coats("iceandfire:hippocampus", HIPPOCAMPUS, 0x4A90B0),
            coats("iceandfire:deathworm", DEATH_WORM, 0xC8A468),
            one("alexsmobs:elephant", ELEPHANT, 0x8F8D8A), one("alexsmobs:grizzly_bear", BEAR, 0x7A5234), one("irons_spellbooks:summoned_polar_bear", BEAR, 0xD6D4CC),
            one("alexsmobs:crocodile", CROCODILE, 0x6C7A44), one("alexsmobs:komodo_dragon", KOMODO, 0x77705A), one("alexsmobs:endergrade", ENDERGRADE, 0xA878B8),
            one("alexsmobs:laviathan", LAVIATHAN, 0x6A4A48), one("alexsmobs:tusklin", TUSKLIN, 0x9C6C50), one("alexsmobs:cosmaw", COSMAW, 0x5A5AA4));
    private static final Map<ResourceLocation, Integer> COATS = new HashMap<>();

    private MountIcons() {}

    private static Map.Entry<String, Kind> one(String id, HudIcons.Icon icon, int colour) {
        return Map.entry(id, new Kind(icon, colour, false));
    }

    private static Map.Entry<String, Kind> coats(String id, HudIcons.Icon icon, int colour) {
        return Map.entry(id, new Kind(icon, colour, true));
    }

    static Picture of(LivingEntity mount) {
        Kind kind = KINDS.get(String.valueOf(ForgeRegistries.ENTITY_TYPES.getKey(mount.getType())));
        if (kind == null) {
            if (!(mount instanceof AbstractHorse)) return PAW;
            kind = HORSE; // skeleton horses, summoned steeds and whatever else a mod makes from a horse
        }
        return new Picture(kind.icon, kind.coats ? coat(mount, kind.colour) : kind.colour);
    }

    private static int coat(LivingEntity mount, int otherwise) {
        ResourceLocation texture;
        try {
            EntityRenderer<? super LivingEntity> renderer = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(mount);
            texture = DRAGONS ? DragonCoat.or(mount, renderer.getTextureLocation(mount)) : renderer.getTextureLocation(mount);
        } catch (RuntimeException | LinkageError e) {
            return otherwise;
        }
        if (texture == null) return otherwise;
        return COATS.computeIfAbsent(texture, t -> read(t, otherwise));
    }

    private static int read(ResourceLocation texture, int otherwise) {
        var file = Minecraft.getInstance().getResourceManager().getResource(texture);
        if (file.isEmpty()) return otherwise;
        double r = 0, g = 0, b = 0, all = 0;
        try (InputStream in = file.get().open(); NativeImage image = NativeImage.read(in)) {
            for (int y = 0; y < image.getHeight(); y++) {
                for (int x = 0; x < image.getWidth(); x++) {
                    int abgr = image.getPixelRGBA(x, y), red = abgr & 255, green = abgr >> 8 & 255, blue = abgr >> 16 & 255;
                    if (abgr >>> 24 <= 200) continue;
                    int sum = red + green + blue;
                    double counts = sum > 120 && sum < 675 ? 1 : .25; // eyes, claws, teeth and outlines count less
                    r += red * counts;
                    g += green * counts;
                    b += blue * counts;
                    all += counts;
                }
            }
        } catch (java.io.IOException | RuntimeException e) {
            return otherwise;
        }
        if (all == 0) return otherwise;
        float[] hsb = Color.RGBtoHSB((int) (r / all), (int) (g / all), (int) (b / all), null);
        int rgb = Color.HSBtoRGB(hsb[0], Math.min(.74F, hsb[1] * 1.2F), hsb[2]);
        float light = (.3F * (rgb >> 16 & 255) + .59F * (rgb >> 8 & 255) + .11F * (rgb & 255)) / 255;
        return HudIcons.shade(rgb, light < .01F ? 1 : Math.min(.78F, Math.max(.33F, light)) / light); // neither lost on the dark ground nor glaring
    }

    /** A dragon's texture is put together from layers while the game runs. The lowest one is its coat. Only loaded with Ice and Fire. */
    private static final class DragonCoat {
        static ResourceLocation or(LivingEntity mount, ResourceLocation texture) {
            return mount instanceof EntityDragonBase dragon ? EnumDragonTextures.getTextureFromDragon(dragon) : texture;
        }
    }
}
