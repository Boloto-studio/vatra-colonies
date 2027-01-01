package studio.boloto.vatracolonies.plans;

import com.ldtteam.structurize.placement.handlers.placement.IPlacementHandler;
import com.ldtteam.structurize.placement.handlers.placement.PlacementHandlers;
import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import com.simibubi.create.content.contraptions.bearing.ClockworkBearingBlockEntity;
import com.simibubi.create.content.contraptions.bearing.WindmillBearingBlockEntity;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmBlockEntity;
import com.simibubi.create.content.trains.station.StationBlockEntity;
import com.simibubi.create.content.trains.track.ITrackBlock;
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
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Create's windmills and large water wheels in building plans. A windmill starts turning by itself once every sail of the plan is up
 * (the plan's bearing says how many: "VatraSails"). Turning sails are no longer blocks, so builders are told not to put them up again.
 * A clock (clockwork bearing) starts the same way; its hands are sails too: two straight rows upwards, the hour hand next to the bearing, the minute hand in front of it.
 * A large water wheel is nine blocks and one item, so it is placed in one go.
 * A mechanical arm whose plan says how many stands (depots) it serves ("VatraDepots") carries a cogwheel between them for ever:
 * every stand is both a place to take from and a place to put down.
 * A train station remembers its track as "so far that way", which is wrong once a plan is turned: it gets the track that lies there after the turn.
 */
public final class Machines implements IPlacementHandler {
    private static final String SAILS = "VatraSails", DEPOTS = "VatraDepots";
    private static final ResourceLocation BEARING = create("windmill_bearing"), CLOCK = create("clockwork_bearing"), WHEEL = create("large_water_wheel"), WHEEL_PART = create("water_wheel_structure"), ARM = create("mechanical_arm"), DEPOT = create("depot"), STATION = create("track_station");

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

    private static boolean encased(ResourceLocation id) {
        return id.getNamespace().equals("create") && id.getPath().endsWith("_encased_shaft");
    }

    private static boolean isSail(BlockState state) {
        ResourceLocation id = id(state);
        return id.getNamespace().equals("create") && (id.getPath().endsWith("_sail") || id.getPath().equals("sail_frame"));
    }

    @Override
    public boolean canHandle(Level level, BlockPos pos, BlockState state) {
        ResourceLocation id = id(state);
        return id.equals(BEARING) || id.equals(CLOCK) || id.equals(WHEEL) || id.equals(WHEEL_PART) || id.equals(ARM) || id.equals(STATION) || encased(id) || isSail(state);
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
        if (isSail(state) && level instanceof ServerLevel server) grow(server, pos, state);
        if (data != null && data.contains(SAILS)) {
            if (level instanceof ServerLevel server) Waiting.of(server).add(pos, data.getInt(SAILS));
        } else if (data != null && data.contains(DEPOTS)) {
            if (level instanceof ServerLevel server) Waiting.of(server).addArm(pos, data.getInt(DEPOTS));
        } else if (data != null) PlacementHandlers.handleTileEntityPlacement(data, level, pos);
        if (id.equals(STATION) && data != null && data.contains("TargetTrack") && level instanceof ServerLevel server) Waiting.of(server).addStation(pos);
        return ActionProcessingResult.SUCCESS;
    }

    @Override
    public List<ItemStack> getRequiredItems(Level level, BlockPos pos, BlockState state, CompoundTag data, boolean complete) {
        List<ItemStack> items = new ArrayList<>();
        ResourceLocation id = id(state);
        if (encased(id)) {          // not an item of its own: a shaft in a casing
            items.add(new ItemStack(ForgeRegistries.ITEMS.getValue(create("shaft"))));
            items.add(new ItemStack(ForgeRegistries.ITEMS.getValue(create(id.getPath().replace("_encased_shaft", "_casing")))));
            return items;
        }
        if (isSail(state) && state.getBlock().asItem() == Items.AIR && !turning(level, pos)) {          // a coloured sail is no item either: a white one and the dye
            items.add(new ItemStack(ForgeRegistries.ITEMS.getValue(create("white_sail"))));
            items.add(new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation(id.getPath().replace("_sail", "_dye")))));
            return items;
        }
        if (!id.equals(WHEEL_PART) && !(isSail(state) && turning(level, pos))) items.add(new ItemStack(state.getBlock()));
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
            if (level.getBlockEntity(pos) instanceof ClockworkBearingBlockEntity clock) {
                if (clock.isRunning()) clock.disassemble();          // power came before the last piece of a hand: back to blocks, then all of them together
                if (hands(level, pos) >= mill.getValue()) clock.assemble();
                if (clock.isRunning()) waiting.remove(pos);
            } else if (!(level.getBlockEntity(pos) instanceof WindmillBearingBlockEntity bearing)) {
                waiting.remove(pos);
            } else if (bearing.isRunning()) {
                waiting.remove(pos);
            } else if (sails(level, pos, mill.getValue(), Set.of()) >= mill.getValue()) {
                bearing.assemble();
                waiting.remove(pos);
            }
        }
        // An upgrade adds sails around a mill that's already turning. Once no new one went up for a while, it stops, and starts again with all of them.
        for (Map.Entry<BlockPos, Long> mill : List.copyOf(waiting.growing.entrySet())) {
            BlockPos pos = mill.getKey();
            if (level.getGameTime() < mill.getValue() || !level.isLoaded(pos)) continue;
            waiting.grown(pos);
            if (!(level.getBlockEntity(pos) instanceof WindmillBearingBlockEntity bearing) || !bearing.isRunning()) continue;
            Set<BlockPos> turning = turningSails(bearing);
            int all = sails(level, pos, 1024, turning);
            if (all <= turning.size()) continue;
            bearing.disassemble();
            waiting.add(pos, all);
        }
        for (Map.Entry<BlockPos, Integer> arm : List.copyOf(waiting.arms.entrySet())) {
            if (level.isLoaded(arm.getKey()) && teach(level, arm.getKey(), arm.getValue())) waiting.removeArm(arm.getKey());
        }
        for (BlockPos station : List.copyOf(waiting.stations)) {
            if (level.isLoaded(station) && aim(level, station)) waiting.removeStation(station);
        }
    }

    /** Points a station at the track its plan meant, whichever way the plan was turned. @return whether it's done with */
    private static boolean aim(ServerLevel level, BlockPos pos) {
        if (!(level.getBlockEntity(pos) instanceof StationBlockEntity station)) return true;
        CompoundTag data = station.saveWithFullMetadata();
        BlockPos planned = NbtUtils.readBlockPos(data.getCompound("TargetTrack"));
        for (Rotation turn : Rotation.values()) {
            BlockPos track = planned.rotate(turn);
            if (!(level.getBlockState(pos.offset(track)).getBlock() instanceof ITrackBlock)) continue;
            if (turn == Rotation.NONE) return true;
            data.put("TargetTrack", NbtUtils.writeBlockPos(track));
            if (turn != Rotation.CLOCKWISE_90) data.putBoolean("TargetDirection", !data.getBoolean("TargetDirection"));
            BlockState state = level.getBlockState(pos);
            level.removeBlockEntity(pos);
            BlockEntity fresh = BlockEntity.loadStatic(pos, state, data);
            if (fresh == null) return true;
            level.setBlockEntity(fresh);
            level.sendBlockUpdated(pos, state, state, Block.UPDATE_ALL);
            return true;
        }
        return false;          // the track isn't there yet
    }

    /** Shows an arm its stands once all of them are there. @return whether it's done with */
    private static boolean teach(ServerLevel level, BlockPos pos, int count) {
        if (!(level.getBlockEntity(pos) instanceof ArmBlockEntity arm)) return true;
        List<BlockPos> stands = new ArrayList<>();
        for (BlockPos near : BlockPos.betweenClosed(pos.offset(-3, -4, -3), pos.offset(3, 0, 3))) {
            if (id(level.getBlockState(near)).equals(DEPOT)) stands.add(near.immutable());
        }
        if (stands.size() < count) return false;
        ListTag points = new ListTag();
        for (String mode : new String[] {"TAKE", "DEPOSIT"}) for (BlockPos stand : stands) {
            CompoundTag point = new CompoundTag();
            point.putString("Type", DEPOT.toString());
            point.put("Pos", NbtUtils.writeBlockPos(stand.subtract(pos)));
            point.putString("Mode", mode);
            points.add(point);
        }
        // a fresh arm reads its stands when it wakes up
        BlockState state = level.getBlockState(pos);
        CompoundTag data = arm.saveWithFullMetadata();
        data.put("InteractionPoints", points);
        level.removeBlockEntity(pos);
        BlockEntity fresh = BlockEntity.loadStatic(pos, state, data);
        if (fresh == null) return true;
        level.setBlockEntity(fresh);
        level.sendBlockUpdated(pos, state, state, Block.UPDATE_ALL);
        int parts = 0;
        for (BlockPos stand : stands) if (!content(level, stand).isEmpty()) parts++;
        for (BlockPos stand : stands) {
            if (parts >= count - 1) break;
            IItemHandler place = handler(level, stand);
            if (place == null || !content(level, stand).isEmpty()) continue;
            ItemStack part = new ItemStack(ForgeRegistries.ITEMS.getValue(create(parts == 0 ? "cogwheel" : "large_cogwheel")));
            if (place.insertItem(0, part, false).isEmpty()) parts++;
        }
        return true;
    }

    private static IItemHandler handler(Level level, BlockPos stand) {
        BlockEntity entity = level.getBlockEntity(stand);
        return entity == null ? null : entity.getCapability(ForgeCapabilities.ITEM_HANDLER).orElse(null);
    }

    private static ItemStack content(Level level, BlockPos stand) {
        IItemHandler place = handler(level, stand);
        return place == null ? ItemStack.EMPTY : place.getStackInSlot(0);
    }

    /** A new sail next to a turning mill: remember that the mill has to take it on. The builder doesn't look at the mill's hub again, so the sails have to tell. */
    private static void grow(ServerLevel level, BlockPos sail, BlockState state) {
        if (!state.hasProperty(BlockStateProperties.FACING)) return;
        Direction out = state.getValue(BlockStateProperties.FACING);
        for (Direction way : new Direction[] {out, out.getOpposite()}) for (AbstractContraptionEntity mill : level.getEntitiesOfClass(AbstractContraptionEntity.class, new AABB(sail).inflate(12))) {
            if (mill.getContraption() == null) continue;
            BlockPos hub = mill.getContraption().anchor.relative(way.getOpposite());
            if (hub.relative(way).get(way.getAxis()) == sail.get(way.getAxis()) && level.getBlockEntity(hub) instanceof WindmillBearingBlockEntity
                && level.getBlockState(hub).getValue(BlockStateProperties.FACING) == way) Waiting.of(level).grow(hub, level.getGameTime() + 300);
        }
    }

    /** Where the sails of a turning mill are when it stands still. */
    private static Set<BlockPos> turningSails(WindmillBearingBlockEntity bearing) {
        Set<BlockPos> found = new HashSet<>();
        if (bearing.getMovedContraption() == null || bearing.getMovedContraption().getContraption() == null) return found;
        var mill = bearing.getMovedContraption().getContraption();
        mill.getBlocks().forEach((pos, block) -> {
            if (isSail(block.state())) found.add(pos.offset(mill.anchor));
        });
        return found;
    }

    /** Pieces of both hands of a clock that stand in front of its bearing as blocks. */
    private static int hands(Level level, BlockPos clock) {
        Direction out = level.getBlockState(clock).getValue(BlockStateProperties.FACING);
        int found = 0;
        for (int layer = 1; layer <= 2; layer++) for (BlockPos pos = clock.relative(out, layer); isSail(level.getBlockState(pos)); pos = pos.above()) found++;
        return found;
    }

    /** Sails that hang together in front of the bearing, with those already turning. */
    private static int sails(Level level, BlockPos bearing, int enough, Set<BlockPos> turning) {
        Direction out = level.getBlockState(bearing).getValue(BlockStateProperties.FACING);
        Set<BlockPos> found = new HashSet<>();
        ArrayDeque<BlockPos> next = new ArrayDeque<>(List.of(bearing.relative(out)));
        while (!next.isEmpty() && found.size() < enough) {
            BlockPos pos = next.poll();
            if (found.contains(pos) || !turning.contains(pos) && !isSail(level.getBlockState(pos))) continue;
            found.add(pos);
            for (Direction side : Direction.values()) if (side.getAxis() != out.getAxis()) next.add(pos.relative(side));
        }
        return found.size();
    }

    /** Windmills that citizens are still putting sails on, and arms that don't have all their stands yet. */
    private static final class Waiting extends SavedData {
        private final Map<BlockPos, Integer> mills = new HashMap<>(), arms = new HashMap<>();
        private final Map<BlockPos, Long> growing = new HashMap<>();
        private final Set<BlockPos> stations = new HashSet<>();

        static Waiting of(ServerLevel level) {
            return level.getDataStorage().computeIfAbsent(Waiting::load, Waiting::new, "vatra_windmills");
        }

        static Waiting load(CompoundTag tag) {
            Waiting waiting = new Waiting();
            for (String key : tag.getAllKeys()) {
                if (key.startsWith("arm")) waiting.arms.put(BlockPos.of(Long.parseLong(key.substring(3))), tag.getInt(key));
                else if (key.startsWith("station")) waiting.stations.add(BlockPos.of(Long.parseLong(key.substring(7))));
                else if (key.startsWith("grow")) waiting.growing.put(BlockPos.of(Long.parseLong(key.substring(4))), tag.getLong(key));
                else waiting.mills.put(BlockPos.of(Long.parseLong(key)), tag.getInt(key));
            }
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

        void grow(BlockPos hub, long when) {
            growing.put(hub.immutable(), when);
            setDirty();
        }

        void grown(BlockPos hub) {
            growing.remove(hub);
            setDirty();
        }

        void addArm(BlockPos pos, int stands) {
            arms.put(pos.immutable(), stands);
            setDirty();
        }

        void removeArm(BlockPos pos) {
            arms.remove(pos);
            setDirty();
        }

        void addStation(BlockPos pos) {
            stations.add(pos.immutable());
            setDirty();
        }

        void removeStation(BlockPos pos) {
            stations.remove(pos);
            setDirty();
        }

        @Override
        public CompoundTag save(CompoundTag tag) {
            mills.forEach((pos, sails) -> tag.putInt(Long.toString(pos.asLong()), sails));
            growing.forEach((pos, when) -> tag.putLong("grow" + pos.asLong(), when));
            arms.forEach((pos, stands) -> tag.putInt("arm" + pos.asLong(), stands));
            for (BlockPos pos : stations) tag.putBoolean("station" + pos.asLong(), true);
            return tag;
        }
    }
}
