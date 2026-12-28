package studio.boloto.vatracolonies.mixin.epicfight;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import studio.boloto.vatracolonies.fighting.Stamina;
import studio.boloto.vatracolonies.skills.KozakEvents;
import studio.boloto.vatracolonies.skills.PlastunEvents;
import yesman.epicfight.api.utils.AttackResult;
import yesman.epicfight.skill.Skill;
import yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch;
import yesman.epicfight.world.damagesource.EpicFightDamageSource;

/** Cheaper dodging and blocking, and which hand hits. For the first, Epic Fight 20.9.7 has an event for this, but ignores the amount it returns. */
@Mixin(value = PlayerPatch.class, remap = false)
public class PlayerPatchMixin {
    @ModifyVariable(method = "consumeForSkill(Lyesman/epicfight/skill/Skill;Lyesman/epicfight/skill/Skill$Resource;FZ)Z", at = @At("HEAD"), argsOnly = true, ordinal = 0, remap = false)
    private float vatra$stamina(float amount, Skill skill, Skill.Resource resource) {
        return resource == Skill.Resource.STAMINA ? KozakEvents.stamina((net.minecraft.world.entity.player.Player) ((PlayerPatch<?>) (Object) this).getOriginal(), skill, amount) : amount;
    }

    /** The first call in serverTick is the recovery. */
    @Redirect(method = "serverTick", at = @At(value = "INVOKE", target = "Lyesman/epicfight/world/capabilities/entitypatch/player/PlayerPatch;setStamina(F)V", ordinal = 0, remap = false), remap = false)
    private void vatra$recover(PlayerPatch<?> player, float stamina) {
        if (Stamina.recovers((net.minecraft.world.entity.player.Player) player.getOriginal())) player.setStamina(stamina);
    }

    /** Other Hand: both items are swapped during an off-hand hit, so remember which hand it was. */
    @Inject(method = "attack", at = @At("HEAD"), remap = false)
    private void vatra$hand(EpicFightDamageSource source, Entity target, InteractionHand hand, CallbackInfoReturnable<AttackResult> result) {
        PlastunEvents.offHand = hand == InteractionHand.OFF_HAND;
    }

    @Inject(method = "attack", at = @At("RETURN"), remap = false)
    private void vatra$handDone(EpicFightDamageSource source, Entity target, InteractionHand hand, CallbackInfoReturnable<AttackResult> result) {
        PlastunEvents.offHand = false;
    }
}
