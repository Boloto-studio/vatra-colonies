package studio.boloto.vatracolonies.mixin.client;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import studio.boloto.vatracolonies.client.AutoBattle;
import studio.boloto.vatracolonies.fighting.FightConfig;
import yesman.epicfight.client.world.capabilites.entitypatch.player.LocalPlayerPatch;
import yesman.epicfight.world.capabilities.item.CapabilityItem;

/** Epic Fight's own switching by item list steps aside for AutoBattle, and its key can't put a weapon in mining mode. */
@Mixin(value = LocalPlayerPatch.class, remap = false)
public class LocalPlayerPatchMixin {
    @Inject(method = "updateHeldItem", at = @At(value = "INVOKE", target = "Lyesman/epicfight/client/world/capabilites/entitypatch/player/AbstractClientPlayerPatch;updateHeldItem(Lyesman/epicfight/world/capabilities/item/CapabilityItem;Lyesman/epicfight/world/capabilities/item/CapabilityItem;)V", shift = At.Shift.AFTER, remap = false), cancellable = true, remap = false)
    private void vatra$ownSwitching(CapabilityItem main, CapabilityItem off, CallbackInfo info) {
        if (FightConfig.autoBattle()) info.cancel();
    }

    @Inject(method = "toMiningMode", at = @At("HEAD"), cancellable = true, remap = false)
    private void vatra$weaponStays(boolean synchronize, CallbackInfo info) {
        LocalPlayerPatch patch = (LocalPlayerPatch) (Object) this;
        LocalPlayer player = patch.getOriginal();
        if (!synchronize || player == null || player.isSpectator() || !AutoBattle.locked(player.getMainHandItem())) return;
        player.displayClientMessage(Component.translatable("vatracolonies.weapon.battle_mode"), true);
        info.cancel();
    }
}
