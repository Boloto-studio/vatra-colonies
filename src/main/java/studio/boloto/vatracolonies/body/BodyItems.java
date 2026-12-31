package studio.boloto.vatracolonies.body;

import de.maxhenkel.corpse.corelib.death.Death;
import de.maxhenkel.corpse.entities.CorpseEntity;
import net.minecraft.core.NonNullList;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkHooks;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * What the server shows of a body: every slot of {@link BodyMenu} leads straight to one place in the body's own lists, so an item is always in
 * one place only, also when two players look into the same body. Which accessory lies in which slot is decided once, when the screen
 * opens. Taking an item leaves an empty place in the list, so the other places don't move.
 */
public final class BodyItems implements Container, BodyPages {
    private record Spot(NonNullList<ItemStack> list, int index) {}

    private final CorpseEntity corpse;
    private final boolean history;
    private final Death death;
    /** For each accessory slot, where among the body's additional items it is, or -1. */
    private final int[] worn = new int[BodyMenu.WORN];
    /** The additional items that didn't fit an accessory slot. */
    private final List<Integer> rest = new ArrayList<>();
    private int page;

    private BodyItems(Player viewer, CorpseEntity corpse, boolean history) {
        this.corpse = corpse;
        this.history = history;
        death = corpse.getDeath();
        List<Accessories.Place> places = Accessories.places(viewer);
        Arrays.fill(worn, -1);
        for (int i = 0; i < death.getAdditionalItems().size(); i++) {
            ItemStack stack = death.getAdditionalItems().get(i);
            if (stack.isEmpty()) continue;
            int slot = free(viewer, places, stack);
            if (slot >= 0) worn[slot] = i;
            else rest.add(i);
        }
    }

    /** The first empty slot this can be worn in, the ones for anything last; -1 if there's none. */
    private int free(Player viewer, List<Accessories.Place> places, ItemStack stack) {
        for (boolean anything : new boolean[]{false, true}) {
            for (int k = 0; k < Math.min(worn.length, places.size()); k++) {
                if (worn[k] < 0 && places.get(k).anything() == anything && Accessories.fits(viewer, places.get(k), stack)) return k;
            }
        }
        return -1;
    }

    public static void open(ServerPlayer player, CorpseEntity corpse, boolean editable, boolean history) {
        NetworkHooks.openScreen(player, new SimpleMenuProvider((id, bag, viewer) -> new BodyMenu(id, bag, new BodyItems(viewer, corpse, history), editable, ""),
                corpse.getDisplayName()), buf -> {
            buf.writeBoolean(editable);
            buf.writeUtf(corpse.getCorpseName() == null ? "" : corpse.getCorpseName());
        });
    }

    // ---- pages: the first has the body's three rows and one for what didn't fit, any further ones four rows of that

    @Override
    public int pages() {
        return 1 + Math.max(0, rest.size() - 9 + BodyMenu.POCKETS - 1) / BodyMenu.POCKETS;
    }

    @Override
    public int page() {
        return page;
    }

    @Override
    public void nextPage() {
        page = (page + 1) % pages();
    }

    @Nullable
    private Spot spot(int slot) {
        if (slot < BodyMenu.HOTBAR) {
            if (page == 0 && slot < 27) return in(death.getMainInventory(), slot + 9);
            int at = page == 0 ? slot - 27 : 9 + (page - 1) * BodyMenu.POCKETS + slot;
            return at < rest.size() ? in(death.getAdditionalItems(), rest.get(at)) : null;
        }
        if (slot < BodyMenu.ARMOR) return in(death.getMainInventory(), slot - BodyMenu.HOTBAR);
        if (slot < BodyMenu.OFFHAND) return in(death.getArmorInventory(), 3 - (slot - BodyMenu.ARMOR)); // helmet first; the list starts with the boots
        if (slot == BodyMenu.OFFHAND) return in(death.getOffHandInventory(), 0);
        int at = worn[slot - BodyMenu.ACCESSORIES];
        return at < 0 ? null : in(death.getAdditionalItems(), at);
    }

    @Nullable
    private static Spot in(NonNullList<ItemStack> list, int index) {
        return index < list.size() ? new Spot(list, index) : null;
    }

    // ---- take all

    /** Accessories and armor go on where there's room, everything else back where it was or into the bag. What doesn't fit stays. */
    @Override
    public void takeAll(Player player, BodyMenu menu) {
        Accessories.putOn(player, death.getAdditionalItems());
        back(death.getArmorInventory(), player.getInventory().armor);
        back(death.getOffHandInventory(), player.getInventory().offhand);
        back(death.getMainInventory(), player.getInventory().items);
        for (List<ItemStack> list : List.of(death.getArmorInventory(), death.getOffHandInventory(), death.getAdditionalItems(), death.getMainInventory())) {
            for (int i = 0; i < list.size(); i++) {
                ItemStack stack = list.get(i);
                if (stack.isEmpty()) continue;
                menu.toBag(stack); // takes from this very stack whatever fits
                if (stack.isEmpty()) list.set(i, ItemStack.EMPTY);
            }
        }
    }

    private static void back(List<ItemStack> from, List<ItemStack> to) {
        for (int i = 0; i < Math.min(from.size(), to.size()); i++) {
            if (from.get(i).isEmpty() || !to.get(i).isEmpty()) continue;
            to.set(i, from.get(i));
            from.set(i, ItemStack.EMPTY);
        }
    }

    // ---- what a slot asks of a container

    @Override
    public int getContainerSize() {
        return BodyMenu.BODY;
    }

    @Override
    public boolean isEmpty() {
        return corpse.isEmpty();
    }

    @Override
    public ItemStack getItem(int slot) {
        Spot spot = spot(slot);
        return spot == null ? ItemStack.EMPTY : spot.list.get(spot.index);
    }

    @Override
    public ItemStack removeItem(int slot, int count) {
        Spot spot = spot(slot);
        return spot == null ? ItemStack.EMPTY : ContainerHelper.removeItem(spot.list, spot.index, count);
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        Spot spot = spot(slot);
        return spot == null ? ItemStack.EMPTY : ContainerHelper.takeItem(spot.list, spot.index);
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        Spot spot = spot(slot);
        if (spot != null) spot.list.set(spot.index, stack);
    }

    @Override
    public void setChanged() {}

    @Override
    public boolean stillValid(Player player) {
        return history || corpse.isAlive() && corpse.distanceTo(player) < 8;
    }

    /** Nobody may empty a body this way. */
    @Override
    public void clearContent() {}
}
