package studio.boloto.vatracolonies.body;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.ModList;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.type.ISlotType;
import top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/** Puts accessories from a dead body straight back on. The body keeps them with the items that had no place in the normal inventory. */
public final class Accessories {
    private Accessories() {}

    /** Takes what can be worn out of these items; what's used up is left as an empty stack. */
    public static void putOn(final Player player, final List<ItemStack> items) {
        if (!player.level().isClientSide && ModList.get().isLoaded("curios")) Curios.putOn(player, items);
    }

    /** A slot for accessories, such as the second one for rings. */
    public record Place(String type, int index, ResourceLocation outline) {
        /** Whether it takes any accessory; those are filled last. */
        boolean anything() {
            return type.equals("curio");
        }
    }

    /** The accessory slots a player has, in the order they lie on the cloth of a dead body. */
    public static List<Place> places(final Player player) {
        return ModList.get().isLoaded("curios") ? Curios.places(player) : List.of();
    }

    /** Whether this can be worn in such a slot. */
    static boolean fits(final Player player, final Place place, final ItemStack item) {
        return ModList.get().isLoaded("curios") && Curios.fits(player, place, item);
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

        private static final List<String> ORDER = List.of("head", "necklace", "curio", "charm", "spellbook", "hands", "belt", "ring", "feet");

        static List<Place> places(final Player player) {
            final List<Place> found = new ArrayList<>();
            CuriosApi.getCuriosInventory(player).ifPresent(worn -> worn.getCurios().forEach((type, place) -> {
                if (!place.isVisible()) return;
                final ResourceLocation outline = CuriosApi.getSlot(type, player.level()).map(ISlotType::getIcon).orElse(new ResourceLocation("curios", "slot/empty_curio_slot"));
                for (int i = 0; i < place.getSlots(); i++) found.add(new Place(type, i, outline));
            }));
            // sorting keeps slots of kinds we don't know in Curios' order, at the end
            found.sort(Comparator.comparingInt(place -> ORDER.contains(place.type()) ? ORDER.indexOf(place.type()) : ORDER.size()));
            return found;
        }

        static boolean fits(final Player player, final Place place, final ItemStack item) {
            return CuriosApi.isStackValid(new SlotContext(place.type(), player, place.index(), false, true), item);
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
