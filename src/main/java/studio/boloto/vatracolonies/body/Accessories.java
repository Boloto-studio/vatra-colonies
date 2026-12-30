package studio.boloto.vatracolonies.body;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.ModList;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Puts accessories from a dead body straight back on. The body keeps them with the items that had no place in the normal inventory. */
public final class Accessories {
    private Accessories() {}

    /** Takes what can be worn out of these items; what's used up is left as an empty stack. */
    public static void putOn(final Player player, final List<ItemStack> items) {
        if (!player.level().isClientSide && ModList.get().isLoaded("curios")) Curios.putOn(player, items);
    }

    private static final class Curios { // only loaded when the mod is there
        static void putOn(final Player player, final List<ItemStack> items) {
            CuriosApi.getCuriosInventory(player).ifPresent(worn -> {
                final List<Map.Entry<String, ICurioStacksHandler>> places = new ArrayList<>(worn.getCurios().entrySet());
                places.sort((a, b) -> Boolean.compare(a.getKey().equals("curio"), b.getKey().equals("curio"))); // "curio" takes anything: last
                for (int i = 0; i < items.size(); i++) {
                    final ItemStack item = items.get(i);
                    if (!item.isEmpty() && place(player, places, item)) items.set(i, item);
                }
            });
        }

        private static boolean place(final Player player, final List<Map.Entry<String, ICurioStacksHandler>> places, final ItemStack item) {
            for (final Map.Entry<String, ICurioStacksHandler> place : places) {
                final var stacks = place.getValue().getStacks();
                for (int slot = 0; slot < stacks.getSlots(); slot++) {
                    if (!stacks.getStackInSlot(slot).isEmpty()) continue;
                    final SlotContext where = new SlotContext(place.getKey(), player, slot, false, true);
                    if (!CuriosApi.isStackValid(where, item) || !stacks.isItemValid(slot, item)) continue;
                    if (!CuriosApi.getCurio(item).map(curio -> curio.canEquip(where)).orElse(true)) continue;
                    stacks.setStackInSlot(slot, item.split(1));
                    return true;
                }
            }
            return false;
        }
    }
}
