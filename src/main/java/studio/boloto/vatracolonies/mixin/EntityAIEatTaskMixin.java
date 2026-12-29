package studio.boloto.vatracolonies.mixin;

import com.minecolonies.core.colony.jobs.JobCook;
import com.minecolonies.core.entity.ai.minimal.EntityAIEatTask;
import com.minecolonies.core.entity.citizen.EntityCitizen;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A hungry cook waited in the restaurant for the cook, who is the cook. Without a free seat MineColonies never ends that wait, so nobody was served
 * any more and the whole city starved next to full racks. Cooks now help themselves, and so does everyone who stood there for a minute.
 */
@Mixin(value = EntityAIEatTask.class, remap = false)
public abstract class EntityAIEatTaskMixin {
    /** The wait is looked at once a second. */
    @Unique private static final int PATIENCE = 60;
    @Shadow @Final private EntityCitizen citizen;
    @Unique private int vatra$stood;

    @Inject(method = "waitForFood", at = @At("RETURN"), cancellable = true)
    private void vatra$helpYourself(CallbackInfoReturnable<EntityAIEatTask.EatingState> next) {
        if (next.getReturnValue() != EntityAIEatTask.EatingState.WAIT_FOR_FOOD) {
            vatra$stood = 0;
        } else if (citizen.getCitizenData().getJob() instanceof JobCook || ++vatra$stood > PATIENCE) {
            vatra$stood = 0;
            next.setReturnValue(EntityAIEatTask.EatingState.GET_FOOD_YOURSELF);
        }
    }
}
