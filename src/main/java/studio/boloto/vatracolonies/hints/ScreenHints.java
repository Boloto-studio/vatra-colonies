package studio.boloto.vatracolonies.hints;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** The hint texts, read from {@code assets/<any>/ui_hints/<name>.json} in any resource pack, and which ones were seen. */
public final class ScreenHints extends SimpleJsonResourceReloadListener {
    /** One label. Points at a slot (its number in the menu) or at an area; positions count from the panel's corner. */
    record Step(int slot, int[] area, String text, int x, int y) {}

    record Hints(ResourceLocation screen, List<Step> steps, @Nullable int[] button) {}

    static final ScreenHints INSTANCE = new ScreenHints();
    private static final Logger LOG = LogUtils.getLogger();
    private static final ResourceLocation INVENTORY = new ResourceLocation("minecraft", "inventory");

    private final Map<ResourceLocation, Hints> byScreen = new HashMap<>();
    private Set<String> seen;

    private ScreenHints() {
        super(new Gson(), "ui_hints");
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        byScreen.clear();
        files.forEach((file, json) -> {
            try {
                Hints hints = read(json.getAsJsonObject());
                byScreen.put(hints.screen, hints);
            } catch (RuntimeException e) {
                LOG.error("Screen hints file {} has a mistake: {}", file, e.getMessage());
            }
        });
        LOG.info("Loaded hints for {} screens", byScreen.size());
    }

    private static Hints read(JsonObject json) {
        List<Step> steps = new ArrayList<>();
        for (JsonElement element : GsonHelper.getAsJsonArray(json, "steps")) {
            JsonObject step = element.getAsJsonObject();
            int[] area = step.has("area") ? ints(step, "area", 4) : null;
            int[] label = ints(step, "label", 2);
            steps.add(new Step(area == null ? GsonHelper.getAsInt(step, "slot") : -1, area, GsonHelper.getAsString(step, "text"), label[0], label[1]));
        }
        if (steps.isEmpty()) throw new IllegalArgumentException("no steps");
        return new Hints(new ResourceLocation(GsonHelper.getAsString(json, "screen")), steps, json.has("button") ? ints(json, "button", 2) : null);
    }

    private static int[] ints(JsonObject json, String key, int count) {
        JsonArray array = GsonHelper.getAsJsonArray(json, key);
        if (array.size() != count) throw new IllegalArgumentException(key + " needs " + count + " numbers");
        int[] out = new int[count];
        for (int i = 0; i < count; i++) out[i] = array.get(i).getAsInt();
        return out;
    }

    @Nullable
    Hints find(AbstractContainerScreen<?> screen) {
        if (screen instanceof InventoryScreen) return byScreen.get(INVENTORY);
        try {
            return byScreen.get(ForgeRegistries.MENU_TYPES.getKey(screen.getMenu().getType()));
        } catch (UnsupportedOperationException e) {
            return null; // menus without a type, such as the creative inventory
        }
    }

    boolean wasSeen(Hints hints) {
        return seen().contains(hints.screen.toString());
    }

    void markSeen(Hints hints) {
        if (!seen().add(hints.screen.toString())) return;
        try {
            Files.write(seenFile(), seen.stream().sorted().toList());
        } catch (IOException e) {
            LOG.warn("Could not remember that the hints for {} were seen", hints.screen, e);
        }
    }

    private Set<String> seen() {
        if (seen == null) {
            seen = new HashSet<>();
            try {
                if (Files.exists(seenFile())) seen.addAll(Files.readAllLines(seenFile()));
            } catch (IOException e) {
                LOG.warn("Could not read which hints were seen", e);
            }
        }
        return seen;
    }

    private static Path seenFile() {
        return Minecraft.getInstance().gameDirectory.toPath().resolve("vatra_hints_seen.txt");
    }
}
