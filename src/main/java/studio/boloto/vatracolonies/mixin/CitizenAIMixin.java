package studio.boloto.vatracolonies.mixin;

import com.minecolonies.api.entity.ai.statemachine.states.IState;
import com.minecolonies.api.entity.ai.statemachine.tickratestatemachine.TickingTransition;
import com.minecolonies.core.entity.ai.workers.CitizenAI;
import com.minecolonies.core.entity.citizen.EntityCitizen;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import studio.boloto.vatracolonies.tavern.Evenings;

/** Adds one more thing a citizen can do besides working, eating and sleeping: an evening at the tavern. */
@Mixin(value = CitizenAI.class, remap = false)
public abstract class CitizenAIMixin {
    @Shadow @Final private EntityCitizen citizen;

    @SuppressWarnings({"unchecked", "rawtypes"})
    @Inject(method = "<init>", at = @At("TAIL"))
    private void vatra$evening(EntityCitizen owner, CallbackInfo info) {
        owner.getCitizenAI().addTransition(new TickingTransition(Evenings.Out.OUT, () -> true, () -> Evenings.tick(owner), 20));
    }

    @Inject(method = "calculateNextState", at = @At("HEAD"), cancellable = true)
    private void vatra$goOut(CallbackInfoReturnable<IState> result) {
        IState evening = Evenings.decide(citizen);
        if (evening != null) result.setReturnValue(evening);
    }
}
