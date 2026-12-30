package studio.boloto.vatracolonies.mixin;

import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import com.minecolonies.core.entity.ai.workers.guard.training.EntityAICombatTraining;
import com.minecolonies.core.util.citizenutils.CitizenItemUtils;
import net.minecraft.world.InteractionHand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import studio.boloto.vatracolonies.plans.DummyStand;

@Mixin(value = EntityAICombatTraining.class, remap = false)
public abstract class EntityAICombatTrainingMixin {
    @Redirect(method = "attackDummy", at = @At(value = "INVOKE", target = "Lcom/minecolonies/core/util/citizenutils/CitizenItemUtils;damageItemInHand(Lcom/minecolonies/api/entity/citizen/AbstractEntityCitizen;Lnet/minecraft/world/InteractionHand;I)V"))
    private void vatra$hit(AbstractEntityCitizen guard, InteractionHand hand, int wear) {
        CitizenItemUtils.damageItemInHand(guard, hand, wear);
        DummyStand.hit(guard);
    }
}
