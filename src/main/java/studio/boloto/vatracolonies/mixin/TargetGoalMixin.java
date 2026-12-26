package studio.boloto.vatracolonies.mixin;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import studio.boloto.vatracolonies.skills.Skills;

/** Gone: enemies that can't see you count twice as fast towards giving up. */
@Mixin(value = TargetGoal.class, remap = false)
public class TargetGoalMixin {
    @Shadow(remap = false) @Final protected Mob f_26135_; // mob
    @Shadow(remap = false) private int f_26134_; // unseenTicks

    @Inject(method = "m_8045_", at = @At("HEAD"), remap = false)
    private void vatra$gone(CallbackInfoReturnable<Boolean> result) {
        LivingEntity target = f_26135_.getTarget();
        if (target != null && Skills.has(target, Skills.plastun("gone")) && !f_26135_.getSensing().hasLineOfSight(target)) f_26134_++;
    }
}
