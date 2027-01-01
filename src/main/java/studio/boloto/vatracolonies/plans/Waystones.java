package studio.boloto.vatracolonies.plans;

import com.ldtteam.structurize.placement.handlers.placement.IPlacementHandler;
import com.ldtteam.structurize.placement.handlers.placement.PlacementHandlers;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.registries.ForgeRegistries;

/** A waystone is two blocks high and one item, so builders place both halves at once and ask for one. Without saved data each one gets its own id and name. */
public final class Waystones implements IPlacementHandler {
    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    public static void register(IEventBus modBus) {
        modBus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(() -> {
            if (ModList.get().isLoaded("waystones")) PlacementHandlers.add(new Waystones());
        }));
    }

    private static boolean upper(BlockState state) {
        return state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER;
    }

    @Override
    public boolean canHandle(Level level, BlockPos pos, BlockState state) {
        return state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF) && "waystones".equals(ForgeRegistries.BLOCKS.getKey(state.getBlock()).getNamespace());
    }

    @Override
    public ActionProcessingResult handle(Level level, BlockPos pos, BlockState state, CompoundTag data, boolean complete, BlockPos center) {
        if (upper(state)) return ActionProcessingResult.PASS;
        if (level.getBlockState(pos) == state && level.getBlockState(pos.above()).is(state.getBlock())) return ActionProcessingResult.PASS; // the one that's there keeps its name
        level.setBlock(pos, state, QUIET);
        level.setBlock(pos.above(), state.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER), QUIET);
        return ActionProcessingResult.SUCCESS;
    }

    @Override
    public List<ItemStack> getRequiredItems(Level level, BlockPos pos, BlockState state, CompoundTag data, boolean complete) {
        List<ItemStack> items = new ArrayList<>();
        if (!upper(state)) items.add(new ItemStack(state.getBlock()));
        return items;
    }
}
