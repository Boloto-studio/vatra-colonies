package studio.boloto.vatracolonies.money;

import com.google.common.collect.ImmutableSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.village.VillagerTradesEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import studio.boloto.vatracolonies.VatraColonies;

import java.util.List;
import java.util.Set;

/**
 * A villager job with the fair rate for swapping coins, and the only one that swaps gold. A villager without a job takes it
 * at a money changer's table, which can be crafted and also stands in some village houses ({@link VillageTables}).
 * Gold has a small stock, because one gold ingot makes 5 coins and would otherwise turn into silver without end.
 */
public final class MoneyChanger {
    private static final String NAME = "money_changer";

    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, VatraColonies.MOD_ID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, VatraColonies.MOD_ID);
    private static final DeferredRegister<PoiType> POIS = DeferredRegister.create(ForgeRegistries.POI_TYPES, VatraColonies.MOD_ID);
    private static final DeferredRegister<VillagerProfession> JOBS = DeferredRegister.create(ForgeRegistries.VILLAGER_PROFESSIONS, VatraColonies.MOD_ID);

    private static final RegistryObject<Block> TABLE = BLOCKS.register("money_table", Table::new);
    private static final RegistryObject<Item> TABLE_ITEM = ITEMS.register("money_table", () -> new BlockItem(TABLE.get(), new Item.Properties()));
    private static final RegistryObject<PoiType> POI = POIS.register(NAME, () -> new PoiType(Set.copyOf(TABLE.get().getStateDefinition().getPossibleStates()), 1, 1));
    private static final RegistryObject<VillagerProfession> JOB = JOBS.register(NAME, () -> {
        ResourceKey<PoiType> poi = ResourceKey.create(Registries.POINT_OF_INTEREST_TYPE, POI.getId());
        return new VillagerProfession(NAME, h -> h.is(poi), h -> h.is(poi), ImmutableSet.of(), ImmutableSet.of(), SoundEvents.VILLAGER_WORK_CARTOGRAPHER);
    });

    private MoneyChanger() {}

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        POIS.register(modBus);
        JOBS.register(modBus);
        modBus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) event.accept(TABLE_ITEM);
        });
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, MoneyChanger::trades);
    }

    static boolean isOne(Villager villager) {
        return villager.getVillagerData().getProfession() == JOB.get();
    }

    static BlockState table() {
        return TABLE.get().defaultBlockState();
    }

    private static void trades(VillagerTradesEvent event) {
        if (event.getType() != JOB.get()) return;
        event.getTrades().values().forEach(List::clear); // Create Broken Bad adds its goods to every job
        swap(event, 1, Price.COPPER, Price.STEP, Price.SILVER, 1, 16);
        swap(event, 1, Price.SILVER, 1, Price.COPPER, Price.STEP, 16);
        swap(event, 2, Price.SILVER, Price.STEP, Price.GOLD, 1, 8);
        swap(event, 2, Price.GOLD, 1, Price.SILVER, Price.STEP, 2);
    }

    private static void swap(VillagerTradesEvent event, int level, String from, int give, String to, int get, int stock) {
        event.getTrades().get(level).add((trader, random) -> CoinTrades.coinsExist()
                ? CoinTrades.swap(from, give, to, get, stock, 2)
                : null);
    }

    private static final class Table extends Block {
        private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 14, 16);

        Table() {
            super(BlockBehaviour.Properties.copy(Blocks.CARTOGRAPHY_TABLE).noOcclusion());
        }

        @Override
        public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return SHAPE;
        }
    }
}
