package studio.boloto.vatracolonies.world;

import com.ferreusveritas.dynamictrees.api.network.MapSignal;
import com.ferreusveritas.dynamictrees.block.branch.BranchBlock;
import com.ferreusveritas.dynamictrees.block.rooty.RootyBlock;
import com.ferreusveritas.dynamictrees.systems.nodemapper.NetVolumeNode;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SpawnerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import studio.boloto.vatracolonies.VatraColonies;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Big trees and burning spawners take longer to break. The event runs for players only, on their own game and on the server, which
 * must agree. Citizens and machines read the block's own hardness, which stays as it is.
 */
@Mod.EventBusSubscriber(modid = VatraColonies.MOD_ID)
public final class BreakTimes {
    private static final float SPAWNER = 5, OBSIDIAN = 50;
    private static final int REMEMBER = 40;

    private record Felling(BlockPos pos, long until, float logs) {}

    /** Counting a tree walks through all of it, so each player's last one is kept for two seconds. */
    private static final Map<Player, Felling> FELLING = new WeakHashMap<>();

    private BreakTimes() {}

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onBreakSpeed(final PlayerEvent.BreakSpeed event) {
        final BlockPos pos = event.getPosition().orElse(null);
        if (pos == null) return;
        final BlockState state = event.getState();
        if (state.getBlock() instanceof SpawnerBlock) {
            if (!FiniteSpawner.enabled()) return;
            final FiniteSpawner spawner = FiniteSpawner.at(event.getEntity().level(), pos);
            if (spawner == null) return;
            event.setNewSpeed(event.getNewSpeed() * (spawner.vatra$isOut() ? 4 : hardSpawner(event.getEntity(), state)));
        } else if (state.getBlock() instanceof BranchBlock branch) {
            slow(event, state, pos, wanted(event.getEntity(), branch, state, pos));
        } else if (state.getBlock() instanceof RootyBlock soil) {
            // digging up the soil fells the tree too, and a shovel would do it in no time
            final Level level = event.getEntity().level();
            final BlockPos trunk = pos.relative(soil.getTrunkDirection(level, pos));
            final BlockState above = level.getBlockState(trunk);
            if (above.getBlock() instanceof BranchBlock branch) slow(event, state, pos, wanted(event.getEntity(), branch, above, trunk));
        }
    }

    private static double wanted(final Player player, final BranchBlock branch, final BlockState state, final BlockPos pos) {
        final int radius = branch.getRadius(state);
        // slim tops leave a giant fir with little wood in all, so the width at the cut counts as well
        final double byWidth = radius > 8 ? (radius * radius - 64) * WorldConfig.HARDNESS_BY_WIDTH.get() : 0;
        return Math.min(WorldConfig.TREE_HARDNESS_MAX.get(), Math.max(byWidth, logs(player, branch, state, pos) * WorldConfig.HARDNESS_PER_LOG.get()));
    }

    private static void slow(final PlayerEvent.BreakSpeed event, final BlockState state, final BlockPos pos, final double wanted) {
        final float hardness = state.getDestroySpeed(event.getEntity().level(), pos);
        if (hardness > 0 && wanted > hardness) event.setNewSpeed((float) (event.getNewSpeed() * hardness / wanted));
    }

    private static float hardSpawner(final Player player, final BlockState state) {
        final float factor = (float) (SPAWNER / WorldConfig.SPAWNER_HARDNESS.get());
        // as with obsidian, anything below a diamond pickaxe is far slower still
        final boolean wrongTool = player.hasCorrectToolForDrops(state) && !player.hasCorrectToolForDrops(Blocks.OBSIDIAN.defaultBlockState());
        return wrongTool ? factor * 0.3f : factor;
    }

    /** Wood in the part that would fall: everything above the cut, as Dynamic Trees counts it. */
    private static float logs(final Player player, final BranchBlock branch, final BlockState state, final BlockPos pos) {
        final Level level = player.level();
        final long now = level.getGameTime();
        synchronized (FELLING) {
            final Felling last = FELLING.get(player);
            if (last != null && last.pos.equals(pos) && now < last.until && last.until - now <= REMEMBER) return last.logs;
        }
        final MapSignal toRoot = branch.analyse(state, level, pos, null, new MapSignal());
        final NetVolumeNode volume = new NetVolumeNode();
        branch.analyse(state, level, pos, toRoot.localRootDir, new MapSignal(volume));
        final float logs = volume.getVolume().getVolume();
        synchronized (FELLING) {
            FELLING.put(player, new Felling(pos.immutable(), now + REMEMBER, logs));
        }
        return logs;
    }

    /** Obsidian survives explosions, so a burning spawner does too. */
    @SubscribeEvent
    public static void onExplosion(final ExplosionEvent.Detonate event) {
        if (!FiniteSpawner.enabled() || WorldConfig.SPAWNER_HARDNESS.get() < OBSIDIAN) return;
        event.getAffectedBlocks().removeIf(pos -> {
            if (!(event.getLevel().getBlockState(pos).getBlock() instanceof SpawnerBlock)) return false;
            final FiniteSpawner spawner = FiniteSpawner.at(event.getLevel(), pos);
            return spawner != null && !spawner.vatra$isOut();
        });
    }
}
