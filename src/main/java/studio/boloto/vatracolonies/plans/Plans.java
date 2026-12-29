package studio.boloto.vatracolonies.plans;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.ldtteam.structurize.storage.StructurePackMeta;
import com.ldtteam.structurize.storage.StructurePacks;
import com.mojang.logging.LogUtils;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;

/** Hands out building plans: our own version where we redecorated a building, in the wood the player chose. */
public final class Plans {
    private static final Map<String, StructurePackMeta> PAINTED = new ConcurrentHashMap<>();

    private Plans() {}

    /** The style behind a name like "Medieval Oak (Fir)", under that same name so that buildings keep it. Null if it isn't one. */
    public static StructurePackMeta painted(String name) {
        Woods.Choice choice = Woods.split(name);
        if (choice == null) return null;
        StructurePackMeta base = StructurePacks.getStructurePack(choice.style());
        if (base == null) return null;
        StructurePackMeta known = PAINTED.get(name);
        if (known != null && known.getPath().equals(base.getPath())) return known;
        JsonObject json = new JsonObject();
        json.addProperty("name", name);
        json.addProperty("icon", base.getIconPath());
        json.addProperty("desc", base.getDesc());
        json.addProperty("version", base.getVersion());
        json.addProperty("pack-format", base.getPackFormat());
        JsonArray authors = new JsonArray(), mods = new JsonArray();
        for (Object author : base.getAuthors()) authors.add(author.toString());
        for (Object mod : base.getModList()) mods.add(mod.toString());
        json.add("authors", authors);
        json.add("mods", mods);
        StructurePackMeta made = new StructurePackMeta(json, base.getPath(), base.getOwner());
        made.setImmutable(true);
        PAINTED.put(name, made);
        return made;
    }

    /** The plan's file, or our own version of it. */
    public static byte[] read(String pack, Path file) throws IOException {
        StructurePackMeta meta = StructurePacks.getStructurePack(pack);
        if (meta != null && file.startsWith(meta.getPath())) {
            Woods.Choice choice = Woods.split(pack);
            String own = "/vatra_plans/" + (choice == null ? pack : choice.style()) + "/" + inside(meta, file);
            try (InputStream in = Plans.class.getResourceAsStream(own)) {
                if (in != null) return in.readAllBytes();
            }
        }
        return Files.readAllBytes(file);
    }

    public static void repaint(CompoundTag plan, String pack, Path file) {
        Woods.Choice choice = Woods.split(pack);
        StructurePackMeta meta = choice == null || plan == null ? null : StructurePacks.getStructurePack(pack);
        if (meta != null) Woods.repaint(plan, Woods.start(choice.style(), inside(meta, file)), choice.wood());
    }

    /** The finished file, for whoever needs it as bytes. */
    public static byte[] bytes(String pack, Path file) {
        try {
            byte[] raw = read(pack, file);
            if (Woods.split(pack) == null) return raw;
            CompoundTag plan = NbtIo.readCompressed(new ByteArrayInputStream(raw));
            repaint(plan, pack, file);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            NbtIo.writeCompressed(plan, out);
            return out.toByteArray();
        } catch (IOException e) {
            LogUtils.getLogger().error("Vatra: could not read the plan {} of {}", file, pack, e);
            return null;
        }
    }

    private static String inside(StructurePackMeta meta, Path file) {
        String path = meta.getSubPath(file).replace('\\', '/');
        return path.startsWith("/") ? path.substring(1) : path;
    }
}
