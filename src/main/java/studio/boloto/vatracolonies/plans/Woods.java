package studio.boloto.vatracolonies.plans;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * The woods a building can start with. A style is stored as "Medieval Oak (Fir)": the city keeps that name for every building,
 * so upgrades and repairs remember the wood by themselves.
 */
public final class Woods {
    public static final List<String> VANILLA = List.of("oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "mangrove", "cherry",
            "bamboo", "crimson", "warped");
    public static final List<String> BIOMES = List.of("fir", "pine", "redwood", "mahogany", "palm", "willow", "dead", "magic", "umbran",
            "hellbark", "jacaranda", "maple", "empyreal");
    /** Furniture doesn't exist in every wood: these are the closest ones. */
    private static final Map<String, String> CLOSEST = Map.ofEntries(Map.entry("bamboo", "birch"), Map.entry("fir", "spruce"),
            Map.entry("pine", "spruce"), Map.entry("redwood", "mangrove"), Map.entry("mahogany", "mangrove"), Map.entry("palm", "jungle"),
            Map.entry("willow", "oak"), Map.entry("dead", "oak"), Map.entry("magic", "warped"), Map.entry("umbran", "dark_oak"),
            Map.entry("hellbark", "crimson"), Map.entry("jacaranda", "cherry"), Map.entry("maple", "acacia"), Map.entry("empyreal", "birch"),
            Map.entry("cherry", "birch"), Map.entry("mangrove", "jungle"), Map.entry("crimson", "mangrove"), Map.entry("warped", "spruce"));
    private static final Pattern NAME = Pattern.compile("(.+) \\(([A-Z][A-Za-z ]+)\\)");
    private static final Pattern LEVEL = Pattern.compile("\\d+$");
    private static JsonObject starts;

    /** A style's own name and the wood chosen for it. */
    public record Choice(String style, String wood) {}

    private Woods() {}

    public static boolean exists(String wood) {
        return VANILLA.contains(wood) || BIOMES.contains(wood) && ForgeRegistries.BLOCKS.containsKey(new ResourceLocation("biomesoplenty", wood + "_planks"));
    }

    public static ResourceLocation planks(String wood) {
        return new ResourceLocation(VANILLA.contains(wood) ? "minecraft" : "biomesoplenty", wood + "_planks");
    }

    /** "dark_oak" becomes "Dark Oak". */
    public static String title(String wood) {
        StringBuilder out = new StringBuilder();
        for (String word : wood.split("_")) out.append(out.isEmpty() ? "" : " ").append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        return out.toString();
    }

    public static String join(String style, String wood) {
        return wood == null ? style : style + " (" + title(wood) + ")";
    }

    /** Null when the name is just a style. */
    public static Choice split(String name) {
        if (name == null || !name.endsWith(")")) return null;
        Matcher m = NAME.matcher(name);
        if (!m.matches()) return null;
        String wood = m.group(2).toLowerCase(java.util.Locale.ROOT).replace(' ', '_');
        return exists(wood) ? new Choice(m.group(1), wood) : null;
    }

    /** The wood a building starts with at level 1, or null if it has none. */
    public static synchronized String start(String style, String path) {
        if (starts == null) {
            starts = new JsonObject();
            try (InputStream in = Woods.class.getResourceAsStream("/vatra_plans/starting_woods.json")) {
                if (in != null) starts = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            } catch (Exception e) {
                com.mojang.logging.LogUtils.getLogger().error("Vatra: the list of starting woods could not be read", e);
            }
        }
        if (!starts.has(style)) return null;
        String plain = path.replace('\\', '/').replaceFirst("\\.blueprint$", "");
        JsonObject list = starts.getAsJsonObject(style);
        String key = list.has(plain) ? plain : LEVEL.matcher(plain).replaceFirst("");
        return list.has(key) ? list.get(key).getAsString() : null;
    }

    /** Replaces the starting wood in a building plan. Woods that come with later levels stay. */
    public static void repaint(CompoundTag plan, String from, String to) {
        if (from == null || from.equals(to)) return;
        ListTag palette = plan.getList("palette", Tag.TAG_COMPOUND);
        for (int i = 0; i < palette.size(); i++) {
            CompoundTag state = palette.getCompound(i);
            state.putString("Name", swap(state.getString("Name"), from, to));
        }
        ListTag extras = plan.getList("tile_entities", Tag.TAG_COMPOUND);
        for (int i = 0; i < extras.size(); i++) {
            CompoundTag wheel = extras.getCompound(i).getCompound("Material");          // the wood of a water wheel
            if (wheel.contains("Name")) wheel.putString("Name", swap(wheel.getString("Name"), from, to));
            CompoundTag looks = extras.getCompound(i).getCompound("textureData");
            for (String part : List.copyOf(looks.getAllKeys())) {
                if (looks.get(part) instanceof StringTag) looks.putString(part, swap(looks.getString(part), from, to));
            }
        }
    }

    /** The same block in another wood, or in the closest wood that has it. Plants stay as they are. */
    static String swap(String id, String from, String to) {
        int colon = id.indexOf(':');
        String space = colon < 0 ? "minecraft" : id.substring(0, colon), path = id.substring(colon + 1);
        if (path.endsWith("_leaves") || path.endsWith("_sapling") || path.contains("structurize")) return id;
        Matcher m = Pattern.compile("(^|_|/)" + from + "(?=_|$)").matcher(path);
        if (!m.find() || from.equals("oak") && path.contains("dark_oak")) return id;
        String base = path.substring(0, m.end(1)) + "%s" + path.substring(m.end());
        for (String wood = to; wood != null; wood = CLOSEST.get(wood)) {
            for (String name : names(base, from, wood)) {
                String[] spaces = space.equals("minecraft") ? new String[] {BIOMES.contains(wood) ? "biomesoplenty" : "minecraft"} : new String[] {space};
                for (String s : spaces) if (ForgeRegistries.BLOCKS.containsKey(new ResourceLocation(s, name))) return s + ":" + name;
            }
        }
        return id;
    }

    /** Nether woods and bamboo call their logs something else. */
    private static List<String> names(String base, String from, String wood) {
        String plain = base;
        if (from.equals("crimson") || from.equals("warped")) plain = plain.replaceFirst("_stem$", "_log").replaceFirst("_hyphae$", "_wood");
        if (from.equals("bamboo")) plain = plain.replaceFirst("_block$", "_log").replaceFirst("_mosaic", "_planks");
        String name = plain.formatted(wood);
        if (wood.equals("crimson") || wood.equals("warped")) return List.of(name.replaceFirst("_log$", "_stem").replaceFirst("_wood$", "_hyphae"));
        if (wood.equals("bamboo")) return List.of(name.replaceFirst("_(log|wood)$", "_block"));
        return List.of(name);
    }
}
