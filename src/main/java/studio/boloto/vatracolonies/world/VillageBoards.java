package studio.boloto.vatracolonies.world;

import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.templatesystem.JigsawReplacementProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import studio.boloto.vatracolonies.VatraColonies;

/**
 * One notice board for every new village, under its little roof on free ground near the middle. The mod Bountiful leaves it to chance:
 * most villages got none and one got four. Its own way is off ("boardGenFrequency": 0). Without that mod nothing happens.
 */
@Mod.EventBusSubscriber(modid = VatraColonies.MOD_ID)
public final class VillageBoards {
    private static final ResourceLocation SHELTER = new ResourceLocation("bountiful", "village/common/bounty_gazebo");
    /** Half its width, how far from the middle to look, and how many chunks around must be there first. */
    private static final int HALF = 2, FAR = 36, CHUNKS = 3;

    private record Village(ServerLevel level, BlockPos middle, List<BoundingBox> taken) {}

    private static final List<Village> waiting = new ArrayList<>();

    private VillageBoards() {}

    @SubscribeEvent
    public static void onChunk(ChunkEvent.Load event) {
        if (!event.isNewChunk() || !(event.getLevel() instanceof ServerLevel level) || !(event.getChunk() instanceof LevelChunk chunk) || chunk.getAllStarts().isEmpty()) return;
        var all = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        chunk.getAllStarts().forEach((structure, start) -> {
            if (start == StructureStart.INVALID_START || !start.isValid() || !all.wrapAsHolder(structure).is(StructureTags.VILLAGE)) return;
            List<BoundingBox> taken = new ArrayList<>();
            start.getPieces().forEach(piece -> taken.add(piece.getBoundingBox()));
            waiting.add(new Village(level, taken.get(0).getCenter(), taken));
        });
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || waiting.isEmpty() || event.getServer().getTickCount() % 40 != 0) return;
        waiting.removeIf(village -> ready(village) && put(village));
    }

    @SubscribeEvent
    public static void onStop(ServerStoppedEvent event) {
        waiting.clear();
    }

    private static boolean ready(Village village) {
        int x = village.middle.getX() >> 4, z = village.middle.getZ() >> 4;
        for (int dx = -CHUNKS; dx <= CHUNKS; dx++) for (int dz = -CHUNKS; dz <= CHUNKS; dz++) if (village.level.getChunkSource().getChunkNow(x + dx, z + dz) == null) return false;
        return true;
    }

    private static boolean put(Village village) {
        StructureTemplate shelter = village.level.getStructureManager().get(SHELTER).orElse(null);
        if (shelter == null) return true;
        List<BlockPos> spots = new ArrayList<>();
        for (int dx = -FAR; dx <= FAR; dx++) for (int dz = -FAR; dz <= FAR; dz++) if (dx * dx + dz * dz <= FAR * FAR) spots.add(village.middle.offset(dx, 0, dz));
        spots.sort(Comparator.comparingDouble(spot -> spot.distSqr(village.middle)));
        for (int steep = 1; steep <= 2; steep++) for (BlockPos spot : spots) {
            BlockPos ground = ground(village, spot, steep);
            if (ground == null) continue;
            int dx = village.middle.getX() - ground.getX(), dz = village.middle.getZ() - ground.getZ();
            Rotation to = Math.abs(dx) > Math.abs(dz) ? dx > 0 ? Rotation.COUNTERCLOCKWISE_90 : Rotation.CLOCKWISE_90 : dz > 0 ? Rotation.NONE : Rotation.CLOCKWISE_180;
            for (int x = -HALF; x <= HALF; x++) for (int z = -HALF; z <= HALF; z++) firm(village.level, ground.offset(x, -1, z));
            BlockPos corner = ground.offset(-HALF, 0, -HALF);
            shelter.placeInWorld(village.level, corner, corner, new StructurePlaceSettings().setRotation(to).setRotationPivot(new BlockPos(HALF, 0, HALF))
                    .addProcessor(JigsawReplacementProcessor.INSTANCE), village.level.random, Block.UPDATE_CLIENTS);
            LogUtils.getLogger().info("Vatra: notice board for the village at {} {}: {}", village.middle.getX(), village.middle.getZ(), ground.toShortString());
            return true;
        }
        LogUtils.getLogger().info("Vatra: no room for a notice board in the village at {} {}", village.middle.getX(), village.middle.getZ());
        return true;
    }

    /** The ground block in the middle of a free, almost flat spot, or null. */
    private static BlockPos ground(Village village, BlockPos spot, int steep) {
        BoundingBox room = new BoundingBox(spot.getX() - HALF - 1, Integer.MIN_VALUE / 2, spot.getZ() - HALF - 1, spot.getX() + HALF + 1, Integer.MAX_VALUE / 2, spot.getZ() + HALF + 1);
        for (BoundingBox box : village.taken) if (box.intersects(room)) return null;
        ServerLevel level = village.level;
        int low = Integer.MAX_VALUE, high = Integer.MIN_VALUE;
        for (int x = -HALF; x <= HALF; x++) for (int z = -HALF; z <= HALF; z++) {
            int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, spot.getX() + x, spot.getZ() + z) - 1;
            low = Math.min(low, top);
            high = Math.max(high, top);
            if (high - low > steep) return null;
            BlockState state = level.getBlockState(new BlockPos(spot.getX() + x, top, spot.getZ() + z));
            if (!(state.is(BlockTags.DIRT) || state.is(BlockTags.SAND) || state.is(BlockTags.TERRACOTTA) || state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(BlockTags.SNOW))) return null;
        }
        for (BlockPos above : BlockPos.betweenClosed(spot.getX() - HALF, high + 1, spot.getZ() - HALF, spot.getX() + HALF, high + 6, spot.getZ() + HALF)) {
            BlockState state = level.getBlockState(above);
            if (!state.isAir() && !state.canBeReplaced() && !(state.getBlock() instanceof LeavesBlock)) return null;
        }
        return new BlockPos(spot.getX(), high, spot.getZ());
    }

    /** Fills the little gap below the floor where the ground is lower, with what lies there. */
    private static void firm(ServerLevel level, BlockPos at) {
        if (!level.getBlockState(at).canBeReplaced()) return;
        BlockPos below = at.below();
        firm(level, below);
        level.setBlock(at, level.getBlockState(below), Block.UPDATE_CLIENTS);
    }
}
