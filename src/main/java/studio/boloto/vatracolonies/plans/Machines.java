package studio.boloto.vatracolonies.plans;

import com.ldtteam.structurize.placement.handlers.placement.IPlacementHandler;
import com.ldtteam.structurize.placement.handlers.placement.PlacementHandlers;
import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import com.simibubi.create.content.contraptions.bearing.WindmillBearingBlockEntity;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Create's windmills and large water wheels in building plans. A windmill starts turning by itself once every sail of the plan is up
 * (the plan's bearing says how many: "VatraSails"). Turning sails are no longer blocks, so builders are told not to put them up again.
 * A large water wheel is nine blocks and one item, so it is placed in one go.
 */
public final class Machines implements IPlacementHandler {
    private static final String SAILS = "VatraSails";
    private static final ResourceLocation BEARING = create("windmill_bearing"), WHEEL = create("large_water_wheel"), WHEEL_PART = create("water_wheel_structure");

    private static ResourceLocation create(String name) {
        return new ResourceLocation("create", name);
    }

    public static void register(IEventBus modBus) {
        modBus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(() -> PlacementHandlers.add(new Machines())));
        MinecraftForge.EVENT_BUS.addListener(Machines::tick);
    }

    private static ResourceLocation id(BlockState state) {
        return ForgeRegistries.BLOCKS.getKey(state.getBlock());
    }

    private static boolean isSail(BlockState state) {
        ResourceLocation id = id(state);
        return id.getNamespace().equals("create") && (id.getPath().endsWith("_sail") || id.getPath().equals("sail_frame"));
    }

    @Override
    public boolean canHandle(Level level, BlockPos pos, BlockState state) {
        ResourceLocation id = id(state);
        return id.equals(BEARING) || id.equals(WHEEL) || id.equals(WHEEL_PART) || isSail(state);
    }

    @Override
    public ActionProcessingResult handle(Level level, BlockPos pos, BlockState state, CompoundTag data, boolean complete, BlockPos center) {
        ResourceLocation id = id(state);
        if (id.equals(WHEEL_PART) || isSail(state) && turning(level, pos)) return ActionProcessingResult.PASS;
        if (id.equals(WHEEL)) {
            Direction.Axis axis = state.getValue(BlockStateProperties.AXIS);
            for (BlockPos around : BlockPos.betweenClosed(pos.offset(-1, -1, -1), pos.offset(1, 1, 1))) {
                if (around.get(axis) != pos.get(axis) || around.equals(pos)) continue;
                if (!level.getBlockState(around).canBeReplaced()) level.setBlock(around, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        if (!level.getBlockState(pos).equals(state)) level.setBlock(pos, state, Block.UPDATE_ALL);
        if (data != null && data.contains(SAILS)) {
            if (level instanceof ServerLevel server) Waiting.of(server).add(pos, data.getInt(SAILS));
        } else if (data != null) PlacementHandlers.handleTileEntityPlacement(data, level, pos);
        return ActionProcessingResult.SUCCESS;
    }

    @Override
    public List<ItemStack> getRequiredItems(Level level, BlockPos pos, BlockState state, CompoundTag data, boolean complete) {
        List<ItemStack> items = new ArrayList<>();
        if (!id(state).equals(WHEEL_PART) && !(isSail(state) && turning(level, pos))) items.add(new ItemStack(state.getBlock()));
        return items;
    }

    /** Is this sail already part of a turning windmill? */
    private static boolean turning(Level level, BlockPos pos) {
        for (AbstractContraptionEntity mill : level.getEntitiesOfClass(AbstractContraptionEntity.class, new AABB(pos).inflate(2))) {
            if (mill.getContraption() != null && mill.getContraption().getBlocks().containsKey(pos.subtract(mill.getContraption().anchor))) return true;
        }
        return false;
    }

    private static void tick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level) || level.getGameTime() % 20 != 0) return;
        Waiting waiting = Waiting.of(level);
        for (Map.Entry<BlockPos, Integer> mill : List.copyOf(waiting.mills.entrySet())) {
            BlockPos pos = mill.getKey();
            if (!level.isLoaded(pos)) continue;
            if (!(level.getBlockEntity(pos) instanceof WindmillBearingBlockEntity bearing) || bearing.isRunning()) {
                waiting.remove(pos);
            } else if (sails(level, pos, mill.getValue()) >= mill.getValue()) {
                bearing.assemble();
                waiting.remove(pos);
            }
        }
    }

    /** Sails that hang together in front of the bearing. */
    private static int sails(Level level, BlockPos bearing, int enough) {
        Direction out = level.getBlockState(bearing).getValue(BlockStateProperties.FACING);
        Set<BlockPos> found = new HashSet<>();
        ArrayDeque<BlockPos> next = new ArrayDeque<>(List.of(bearing.relative(out)));
        while (!next.isEmpty() && found.size() < enough) {
            BlockPos pos = next.poll();
            if (found.contains(pos) || !isSail(level.getBlockState(pos))) continue;
            found.add(pos);
            for (Direction side : Direction.values()) if (side.getAxis() != out.getAxis()) next.add(pos.relative(side));
        }
        return found.size();
    }

    /** Windmills that citizens are still putting sails on. */
    private static final class Waiting extends SavedData {
        private final Map<BlockPos, Integer> mills = new HashMap<>();

        static Waiting of(ServerLevel level) {
            return level.getDataStorage().computeIfAbsent(Waiting::load, Waiting::new, "vatra_windmills");
        }

        static Waiting load(CompoundTag tag) {
            Waiting waiting = new Waiting();
            for (String key : tag.getAllKeys()) waiting.mills.put(BlockPos.of(Long.parseLong(key)), tag.getInt(key));
            return waiting;
        }

        void add(BlockPos pos, int sails) {
            mills.put(pos.immutable(), sails);
            setDirty();
        }

        void remove(BlockPos pos) {
            mills.remove(pos);
            setDirty();
        }

        @Override
        public CompoundTag save(CompoundTag tag) {
            mills.forEach((pos, sails) -> tag.putInt(Long.toString(pos.asLong()), sails));
            return tag;
        }
    }
}
