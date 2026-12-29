package studio.boloto.vatracolonies.carts;

import com.jusipat.astikorcartsredux.AstikorCartsRedux;
import com.jusipat.astikorcartsredux.item.CartItem;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.state.properties.WoodType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import studio.boloto.vatracolonies.VatraColonies;

/**
 * Carts in the woods of Biomes O' Plenty. AstikorCarts Redux makes them for Minecraft's own woods only, but looks each cart up in a list by wood,
 * so ours join that list. Pictures, recipes and names are written by tools/wood_carts.py; WoodCartLooks puts the carts' looks together.
 */
public final class WoodCarts {
    static final String FROM = "biomesoplenty";
    static final List<String> WOODS = List.of("fir", "pine", "maple", "redwood", "mahogany", "jacaranda", "palm", "willow", "dead", "magic", "umbran", "hellbark", "empyreal");
    /** The cart mod's plough, seed drill and reaper can't be made in Vatra. */
    static final List<String> KINDS = List.of("supply_cart", "hand_cart", "animal_cart");

    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, VatraColonies.MOD_ID);
    private static final Map<String, Map<String, RegistryObject<Item>>> MADE = new HashMap<>();

    private WoodCarts() {}

    public static void register(IEventBus bus) {
        for (String kind : KINDS) for (String wood : WOODS)
            MADE.computeIfAbsent(kind, k -> new HashMap<>()).put(wood, ITEMS.register(wood + "_" + kind, () -> new CartItem(type(wood), kind, new Item.Properties().stacksTo(1))));
        ITEMS.register(bus);
        bus.addListener(WoodCarts::join);
    }

    private static WoodType type(String wood) {
        return WoodType.values().filter(each -> each.name().equals(FROM + ":" + wood)).findFirst().orElseThrow(() -> new IllegalStateException("No wood " + FROM + ":" + wood));
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void join(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> MADE.forEach((kind, woods) -> {
            Map list = (Map) ((Map) AstikorCartsRedux.CARTS).get(kind);
            woods.forEach((wood, item) -> list.put(type(wood), item));
        }));
    }
}
