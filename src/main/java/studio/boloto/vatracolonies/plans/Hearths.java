package studio.boloto.vatracolonies.plans;

import com.ldtteam.structurize.placement.handlers.placement.IPlacementHandler;
import com.ldtteam.structurize.placement.handlers.placement.PlacementHandlers;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Cold Sweat's hearth is two blocks high and one item. Its lower half breaks when something stands where the upper half goes, which is
 * what a citizen finds when a house is upgraded. So builders place both halves at once, for one hearth.
 */
public final class Hearths implements IPlacementHandler {
    private static final ResourceLocation BOTTOM = new ResourceLocation("cold_sweat", "hearth_bottom"), TOP = new ResourceLocation("cold_sweat", "hearth_top");
    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    public static void register(IEventBus modBus) {
        modBus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(() -> {
            if (ForgeRegistries.BLOCKS.containsKey(BOTTOM) && ForgeRegistries.BLOCKS.containsKey(TOP)) PlacementHandlers.add(new Hearths());
        }));
    }

    private static boolean is(BlockState state, ResourceLocation id) {
        return id.equals(ForgeRegistries.BLOCKS.getKey(state.getBlock()));
    }

    @Override
    public boolean canHandle(Level level, BlockPos pos, BlockState state) {
        return is(state, BOTTOM) || is(state, TOP);
    }

    @Override
    public ActionProcessingResult handle(Level level, BlockPos pos, BlockState state, CompoundTag data, boolean complete, BlockPos center) {
        if (is(state, TOP)) return ActionProcessingResult.PASS;
        BlockState upper = ForgeRegistries.BLOCKS.getValue(TOP).defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, state.getValue(HorizontalDirectionalBlock.FACING));
        if (!is(level.getBlockState(pos.above()), TOP)) level.setBlock(pos.above(), upper, QUIET);
        level.setBlock(pos, state, QUIET);
        if (data != null) PlacementHandlers.handleTileEntityPlacement(data, level, pos);
        return ActionProcessingResult.SUCCESS;
    }

    @Override
    public List<ItemStack> getRequiredItems(Level level, BlockPos pos, BlockState state, CompoundTag data, boolean complete) {
        List<ItemStack> items = new ArrayList<>();
        if (is(state, BOTTOM)) items.add(new ItemStack(state.getBlock()));
        return items;
    }
}
