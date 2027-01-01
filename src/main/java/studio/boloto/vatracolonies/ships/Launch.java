package studio.boloto.vatracolonies.ships;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayDeque;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;

/**
 * A ship that's launched at its helm takes its blocks out of the water and leaves a hole. In this pack water doesn't fill a hole by itself
 * (no endless water), so the ship would drop into it and turn over. This closes the hole with water the moment the ship is free.
 */
public final class Launch {
    private static final int WIDE = 64, DEEP = 40;
    private final ServerLevel level;
    private final BlockPos helm;
    private final LongOpenHashSet solid = new LongOpenHashSet();

    /** Looks at what stands around and below the helm before the ship is made. */
    public Launch(ServerLevel level, BlockPos helm) {
        this.level = level;
        this.helm = helm;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = -WIDE; x <= WIDE; x++) for (int z = -WIDE; z <= WIDE; z++) {
            if (!level.isLoaded(pos.set(helm.getX() + x, helm.getY(), helm.getZ() + z))) continue;
            for (int y = Math.max(level.getMinBuildHeight(), helm.getY() - DEEP); y <= helm.getY(); y++) {
                BlockState state = level.getBlockState(pos.setY(y));
                if (!state.isAir() && !(state.getFluidState().isSource() && state.getCollisionShape(level, pos).isEmpty())) solid.add(pos.asLong());
            }
        }
    }

    /** Fills what the ship left open, from the water around it: sideways and down, never up. */
    public int fill() {
        LongOpenHashSet gone = new LongOpenHashSet();
        Long2IntOpenHashMap keel = new Long2IntOpenHashMap();          // the lowest block the ship had in each column
        keel.defaultReturnValue(Integer.MAX_VALUE);
        solid.forEach((long key) -> {
            BlockPos pos = BlockPos.of(key);
            if (!level.getBlockState(pos).isAir()) return;
            gone.add(key);
            long column = BlockPos.asLong(pos.getX(), 0, pos.getZ());
            keel.put(column, Math.min(keel.get(column), pos.getY()));
        });
        ArrayDeque<BlockPos> next = new ArrayDeque<>();
        gone.forEach((long key) -> {
            BlockPos pos = BlockPos.of(key);
            for (Direction side : Direction.values()) if (side != Direction.DOWN && water(pos.relative(side))) {
                next.add(pos);
                break;
            }
        });
        int filled = 0;
        while (!next.isEmpty()) {
            BlockPos pos = next.poll();
            BlockState state = level.getBlockState(pos);
            if (!state.isAir() && !(state.is(Blocks.WATER) && !state.getFluidState().isSource())) continue;
            if (keel.get(BlockPos.asLong(pos.getX(), 0, pos.getZ())) > pos.getY()) continue;          // never where the ship wasn't
            if (Math.abs(pos.getX() - helm.getX()) > WIDE || Math.abs(pos.getZ() - helm.getZ()) > WIDE) continue;
            level.setBlock(pos, Blocks.WATER.defaultBlockState(), Block.UPDATE_CLIENTS);
            filled++;
            for (Direction side : Direction.values()) if (side != Direction.UP) next.add(pos.relative(side));
        }
        return filled;
    }

    private boolean water(BlockPos pos) {
        FluidState fluid = level.getFluidState(pos);
        return fluid.isSource() && fluid.is(Fluids.WATER);
    }
}
