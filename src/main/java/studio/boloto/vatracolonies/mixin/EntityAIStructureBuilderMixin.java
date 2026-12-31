package studio.boloto.vatracolonies.mixin;

import com.minecolonies.core.colony.buildings.workerbuildings.BuildingBuilder;
import com.minecolonies.core.colony.jobs.JobBuilder;
import com.minecolonies.core.entity.ai.workers.AbstractEntityAIStructureWithWorkOrder;
import com.minecolonies.core.entity.ai.workers.builder.EntityAIStructureBuilder;
import net.minecraft.core.BlockPos;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A builder picks a place to stand for each block and never gave up on it: once down from a wall he couldn't climb again, he walked in circles for minutes.
 * After 20 seconds on one block he looks for another place, and after three tries he places it from where he is.
 */
@Mixin(value = EntityAIStructureBuilder.class, remap = false)
public abstract class EntityAIStructureBuilderMixin extends AbstractEntityAIStructureWithWorkOrder<JobBuilder, BuildingBuilder> {
    @Unique private static final int PATIENCE = 400, TRIES = 3;
    @Unique private BlockPos vatra$block;
    @Unique private long vatra$since, vatra$last;
    @Unique private int vatra$tries;

    private EntityAIStructureBuilderMixin(@NotNull JobBuilder job) {
        super(job);
    }

    @Inject(method = "walkToConstructionSite", at = @At("HEAD"), cancellable = true)
    private void vatra$giveUp(BlockPos block, CallbackInfoReturnable<Boolean> result) {
        long now = world.getGameTime();
        if (!block.equals(vatra$block)) {
            vatra$block = block.immutable();
            vatra$since = now;
            vatra$tries = 0;
        } else if (now - vatra$last > 100) vatra$since = now; // he ate or slept in between
        vatra$last = now;
        if (now - vatra$since <= PATIENCE) return;
        vatra$since = now;
        workFrom = null;
        if (++vatra$tries >= TRIES) {
            vatra$tries = 0;
            result.setReturnValue(true);
        }
    }
}
