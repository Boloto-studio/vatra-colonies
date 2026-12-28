package studio.boloto.vatracolonies.mixin;

import com.minecolonies.core.entity.ai.combat.AttackMoveAI;
import com.minecolonies.core.entity.ai.combat.TargetAI;
import com.minecolonies.core.entity.mobs.aitasks.RaiderMeleeAI;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.fml.ModList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import studio.boloto.vatracolonies.fighters.RaiderPatch;

/** Raiders swing with Epic Fight's moves, which have to reach the target, instead of hurting it from where they stand. */
@Mixin(value = RaiderMeleeAI.class, remap = false)
public abstract class RaiderMeleeAIMixin extends AttackMoveAI {
    private RaiderMeleeAIMixin() {
        super(null, null);
    }

    @Inject(method = "doAttack", at = @At("HEAD"), cancellable = true, remap = false)
    private void vatra$move(LivingEntity target, CallbackInfo info) {
        if (ModList.get().isLoaded("epicfight") && RaiderPatch.strike((LivingEntity) user, target)) info.cancel();
    }
}
