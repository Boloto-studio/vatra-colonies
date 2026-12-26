package studio.boloto.vatracolonies.mixin.epicfight;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import studio.boloto.vatracolonies.skills.KozakEvents;
import yesman.epicfight.skill.Skill;
import yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch;

/** Cheaper dodging and blocking. Epic Fight 20.9.7 has an event for this, but ignores the amount it returns. */
@Mixin(value = PlayerPatch.class, remap = false)
public class PlayerPatchMixin {
    @ModifyVariable(method = "consumeForSkill(Lyesman/epicfight/skill/Skill;Lyesman/epicfight/skill/Skill$Resource;FZ)Z", at = @At("HEAD"), argsOnly = true, ordinal = 0, remap = false)
    private float vatra$stamina(float amount, Skill skill, Skill.Resource resource) {
        return resource == Skill.Resource.STAMINA ? KozakEvents.stamina((net.minecraft.world.entity.player.Player) ((PlayerPatch<?>) (Object) this).getOriginal(), skill, amount) : amount;
    }
}
