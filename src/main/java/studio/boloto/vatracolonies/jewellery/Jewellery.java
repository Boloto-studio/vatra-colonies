package studio.boloto.vatracolonies.jewellery;

import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import studio.boloto.vatracolonies.VatraColonies;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Rings and necklaces with a small bonus while worn in a Curios slot. Recipes and chests are in the pack, kubejs/server_scripts/jewellery.js. */
public final class Jewellery {
    private static final String RING = "ring", NECKLACE = "necklace";
    private static final Operation ADD = Operation.ADDITION, BY = Operation.MULTIPLY_BASE;

    /** The attribute is looked up by name when worn, because most belong to other mods. */
    record Bonus(String attribute, Operation operation, double amount) {}

    /** ownText: lines of our own in the tooltip (vatracolonies.jewellery.id.n), 0 where Curios' automatic lines are clear. */
    record Piece(String id, String slot, int ownText, Bonus... bonuses) {}

    private static final List<Piece> PIECES = List.of(
            new Piece("lapis_ring", RING, 0, new Bonus("irons_spellbooks:max_mana", ADD, 20), new Bonus("irons_spellbooks:mana_regen", BY, 0.05)),
            new Piece("amethyst_ring", RING, 1, new Bonus("puffish_attributes:stealth", BY, 0.1)),
            new Piece("emerald_ring", RING, 0, new Bonus("minecraft:generic.luck", ADD, 1)),
            new Piece("sapphire_ring", RING, 1, new Bonus("cold_sweat:heat_dampening", ADD, 0.1)),
            new Piece("rose_quartz_ring", RING, 0, new Bonus("forge:block_reach", ADD, 0.5)),
            new Piece("diamond_ring", RING, 0, new Bonus("epicfight:staminar", BY, 0.1)),
            new Piece("coral_necklace", NECKLACE, 0, new Bonus("forge:swim_speed", BY, 0.15)),
            new Piece("emerald_necklace", NECKLACE, 0, new Bonus("minecraft:generic.max_health", ADD, 2)),
            new Piece("pearl_necklace", NECKLACE, 2, new Bonus("puffish_attributes:fall_reduction", BY, 0.2), new Bonus("puffish_attributes:sprinting_speed", BY, 0.03)),
            new Piece("quartz_necklace", NECKLACE, 1, new Bonus("puffish_attributes:repair_cost", BY, -0.1)),
            new Piece("sapphire_necklace", NECKLACE, 0, new Bonus("irons_spellbooks:max_mana", ADD, 40), new Bonus("irons_spellbooks:spell_resist", BY, 0.05)),
            new Piece("diamond_necklace", NECKLACE, 2, new Bonus("minecraft:generic.armor", ADD, 1), new Bonus("minecraft:generic.knockback_resistance", ADD, 0.05)));

    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, VatraColonies.MOD_ID);
    private static final Map<Piece, RegistryObject<Item>> ALL = new LinkedHashMap<>();

    static {
        PIECES.forEach(piece -> ALL.put(piece, ITEMS.register(piece.id, () -> new Item(new Item.Properties().stacksTo(1)))));
    }

    private Jewellery() {}

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        modBus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) ALL.values().forEach(event::accept);
        });
        modBus.addListener((FMLCommonSetupEvent event) -> {
            // WornPiece uses Curios' classes, so it must not be touched without that mod
            if (ModList.get().isLoaded("curios")) event.enqueueWork(() -> ALL.forEach((piece, item) -> WornPiece.register(item.get(), piece)));
        });
    }
}
