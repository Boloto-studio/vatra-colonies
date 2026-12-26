package studio.boloto.vatracolonies.mixin.epicfight;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import studio.boloto.vatracolonies.skills.KozakEvents;
import yesman.epicfight.world.capabilities.entitypatch.HurtableEntityPatch;

/** Keep Away and Broad Shoulders: Epic Fight pushes enemies itself instead of using the game's knockback. */
@Mixin(value = HurtableEntityPatch.class, remap = false)
public class HurtableEntityPatchMixin {
    @ModifyVariable(method = "knockBackEntity", at = @At("HEAD"), argsOnly = true, ordinal = 0, remap = false)
    private float vatra$knockBack(float power) {
        return KozakEvents.knockBack((net.minecraft.world.entity.Entity) ((HurtableEntityPatch<?>) (Object) this).getOriginal(), power);
    }
}
