package studio.boloto.vatracolonies.supply;

import com.google.gson.JsonObject;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.items.ItemHandlerHelper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.Reader;

/**
 * A barrel of building materials for a player's first supply camp or ship, matching the building style they placed.
 * What goes in is set per style in the data file data/vatra/supply_crates.json.
 */
public final class SupplyCrate {
    private static final Logger LOG = LoggerFactory.getLogger("vatracolonies");
    private static final ResourceLocation FILE = new ResourceLocation("vatra", "supply_crates.json");
    private static final int SLOTS = 27;

    private SupplyCrate() {}

    public static void give(ServerPlayer player, String style) {
        var file = player.server.getResourceManager().getResource(FILE);
        if (file.isEmpty()) return;
        NonNullList<ItemStack> items = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
        try (Reader reader = file.get().openAsReader()) {
            JsonObject json = GsonHelper.parse(reader);
            JsonObject styles = GsonHelper.getAsJsonObject(json, "styles");
            fill(items, GsonHelper.getAsJsonObject(styles.has(style) ? styles : json, styles.has(style) ? style : "default"));
        } catch (Exception e) {
            LOG.error("Could not read {}", FILE, e);
            return;
        }

        ItemStack crate = new ItemStack(Items.BARREL);
        CompoundTag contents = new CompoundTag();
        ContainerHelper.saveAllItems(contents, items);
        crate.addTagElement("BlockEntityTag", contents);
        crate.setHoverName(Component.translatable("item.vatracolonies.supply_crate").withStyle(s -> s.withItalic(false)));
        ItemHandlerHelper.giveItemToPlayer(player, crate);
        player.sendSystemMessage(Component.translatable("message.vatracolonies.supply_crate"));
    }

    private static void fill(NonNullList<ItemStack> items, JsonObject contents) {
        int slot = 0;
        for (var entry : contents.entrySet()) {
            Item item = BuiltInRegistries.ITEM.get(new ResourceLocation(entry.getKey()));
            if (item == Items.AIR) {
                LOG.warn("Unknown item {} in {}", entry.getKey(), FILE);
                continue;
            }
            int max = new ItemStack(item).getMaxStackSize();
            for (int left = entry.getValue().getAsInt(); left > 0 && slot < SLOTS; left -= max) {
                items.set(slot++, new ItemStack(item, Math.min(left, max)));
            }
        }
    }
}
