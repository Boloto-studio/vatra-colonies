package studio.boloto.vatracolonies.screenart;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import studio.boloto.vatracolonies.VatraColonies;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Draws a picture of any size in place of an item screen's panel, described by {@code assets/<any>/ui_screens/<name>.json}.
 * The mod's own texture stays as it is, so other places that use it (JEI's recipe pages) are not affected.
 */
public final class ScreenArt extends SimpleJsonResourceReloadListener {
    /** A small moving part (flame, arrow) drawn somewhere else than the mod puts it. */
    private record Move(int u, int v, int w, int h, int dx, int dy) {}

    private record Art(ResourceLocation texture, ResourceLocation picture, int x, int y, int size, @Nullable ResourceLocation sprites, List<Move> moves) {}

    private static final ScreenArt INSTANCE = new ScreenArt();
    private static final Logger LOG = LogUtils.getLogger();
    private static final ResourceLocation INVENTORY = new ResourceLocation("minecraft", "inventory");

    private final Map<ResourceLocation, Art> byScreen = new HashMap<>();

    private ScreenArt() {
        super(new Gson(), "ui_screens");
    }

    @Mod.EventBusSubscriber(modid = VatraColonies.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class Setup {
        @SubscribeEvent
        public static void reloadListeners(RegisterClientReloadListenersEvent event) {
            event.registerReloadListener(INSTANCE);
        }
    }

    /** The registered name of a screen's menu, or null for menus without one, such as the creative inventory. */
    @Nullable
    public static ResourceLocation idOf(AbstractContainerScreen<?> screen) {
        if (screen instanceof InventoryScreen) return INVENTORY;
        try {
            return ForgeRegistries.MENU_TYPES.getKey(screen.getMenu().getType());
        } catch (UnsupportedOperationException e) {
            return null;
        }
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        byScreen.clear();
        files.forEach((file, element) -> {
            try {
                JsonObject json = element.getAsJsonObject();
                JsonArray at = GsonHelper.getAsJsonArray(json, "at");
                List<Move> moves = new ArrayList<>();
                for (JsonElement e : GsonHelper.getAsJsonArray(json, "moves", new JsonArray())) {
                    JsonArray from = GsonHelper.getAsJsonArray(e.getAsJsonObject(), "sprite"), by = GsonHelper.getAsJsonArray(e.getAsJsonObject(), "by");
                    moves.add(new Move(from.get(0).getAsInt(), from.get(1).getAsInt(), from.get(2).getAsInt(), from.get(3).getAsInt(), by.get(0).getAsInt(), by.get(1).getAsInt()));
                }
                byScreen.put(location(json, "screen"), new Art(location(json, "texture"), location(json, "picture"), at.get(0).getAsInt(), at.get(1).getAsInt(),
                        GsonHelper.getAsInt(json, "size", 256), json.has("sprites") ? location(json, "sprites") : null, moves));
            } catch (RuntimeException e) {
                LOG.error("Screen art file {} has a mistake: {}", file, e.getMessage());
            }
        });
        LOG.info("Loaded art for {} screens", byScreen.size());
    }

    private static ResourceLocation location(JsonObject json, String key) {
        return new ResourceLocation(GsonHelper.getAsString(json, key));
    }

    /** @return true if the open screen has its own art and this piece was drawn from it */
    public static boolean draw(GuiGraphics g, ResourceLocation texture, int x, int y, int u, int v, int w, int h) {
        if (INSTANCE.byScreen.isEmpty() || !(Minecraft.getInstance().screen instanceof AbstractContainerScreen<?> screen)) return false;
        Art art = INSTANCE.byScreen.get(idOf(screen));
        if (art == null || !art.texture.equals(texture)) return false;
        if (u == 0 && v == 0 && w == screen.getXSize() && h == screen.getYSize()) {
            g.blit(art.picture, x + art.x, y + art.y, 0f, 0f, art.size, art.size, art.size, art.size);
            return true;
        }
        if (art.sprites == null) return false;
        for (Move move : art.moves) {
            if (u >= move.u && v >= move.v && u < move.u + move.w && v < move.v + move.h) {
                x += move.dx;
                y += move.dy;
                break;
            }
        }
        g.blit(art.sprites, x, y, (float) u, (float) v, w, h, 256, 256);
        return true;
    }
}
