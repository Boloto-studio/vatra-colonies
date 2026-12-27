package studio.boloto.vatracolonies.mixin.epicfight;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import yesman.epicfight.skill.SkillSlots;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;
import yesman.epicfight.world.entity.DeathHarvestOrb;

/** The soul of a killed enemy flies to the player and fills the weapon's skill. The game crashed if they had put the weapon away by then. */
@Mixin(value = DeathHarvestOrb.class, remap = false)
public class DeathHarvestOrbMixin {
    @Shadow
    private Player dest;

    // tick()
    @Inject(method = "m_8119_", at = @At("HEAD"), cancellable = true, remap = false)
    private void vatra$nobodyToFill(CallbackInfo ci) {
        Entity orb = (Entity) (Object) this;
        if (orb.level().isClientSide()) return;
        ServerPlayerPatch player = dest == null || dest.isRemoved() ? null : EpicFightCapabilities.getEntityPatch(dest, ServerPlayerPatch.class);
        if (player != null && player.getSkill(SkillSlots.WEAPON_INNATE).getSkill() != null) return;
        orb.discard();
        ci.cancel();
    }
}
