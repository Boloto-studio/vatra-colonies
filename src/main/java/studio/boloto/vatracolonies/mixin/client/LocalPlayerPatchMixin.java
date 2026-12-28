package studio.boloto.vatracolonies.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import studio.boloto.vatracolonies.fighting.FightConfig;
import yesman.epicfight.client.world.capabilites.entitypatch.player.LocalPlayerPatch;
import yesman.epicfight.world.capabilities.item.CapabilityItem;

/** Epic Fight's own switching by item list steps aside for AutoBattle. */
@Mixin(value = LocalPlayerPatch.class, remap = false)
public class LocalPlayerPatchMixin {
    @Inject(method = "updateHeldItem", at = @At(value = "INVOKE", target = "Lyesman/epicfight/client/world/capabilites/entitypatch/player/AbstractClientPlayerPatch;updateHeldItem(Lyesman/epicfight/world/capabilities/item/CapabilityItem;Lyesman/epicfight/world/capabilities/item/CapabilityItem;)V", shift = At.Shift.AFTER, remap = false), cancellable = true, remap = false)
    private void vatra$ownSwitching(CapabilityItem main, CapabilityItem off, CallbackInfo info) {
        if (FightConfig.autoBattle()) info.cancel();
    }
}
