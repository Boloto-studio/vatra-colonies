package studio.boloto.vatracolonies.mixin.recruits;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import studio.boloto.vatracolonies.world.Guards;

/**
 * Recruits should defend a village from a player its villagers hate, but the check is the wrong way round and skips every villager, so
 * they never did. It would also never forget the player, and set a player's own soldiers on them. This answers instead.
 */
@Pseudo
@Mixin(targets = "com.talhanation.recruits.entities.ai.RecruitDefendVillageFromPlayerGoal", remap = false)
public abstract class DefendVillageMixin extends TargetGoal {
    @Shadow(remap = false) private LivingEntity potentialTarget;

    private DefendVillageMixin(final Mob mob) {
        super(mob, false);
    }

    // canUse
    @Inject(method = "m_8036_", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void vatra$defend(CallbackInfoReturnable<Boolean> result) {
        potentialTarget = mob.getRandom().nextInt(10) == 0 && !Guards.isHired(mob) ? Guards.hatedPlayer(mob) : null;
        result.setReturnValue(potentialTarget != null);
    }
}
