package studio.boloto.vatracolonies.mixin.epicfight;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import studio.boloto.vatracolonies.hud.VatraHud;
import yesman.epicfight.client.gui.BattleModeGui;
import yesman.epicfight.client.world.capabilites.entitypatch.player.LocalPlayerPatch;

/** Hides Epic Fight's own stamina bar, as the HUD shows it. The bar is only drawn when the highest stamina is above 0. */
@Mixin(value = BattleModeGui.class, remap = false)
public class BattleModeGuiMixin {
    @Redirect(method = "renderGui", at = @At(value = "INVOKE", target = "Lyesman/epicfight/client/world/capabilites/entitypatch/player/LocalPlayerPatch;getMaxStamina()F", ordinal = 0), remap = false)
    private float vatra$noStaminaBar(LocalPlayerPatch player) {
        return VatraHud.on() ? 0 : player.getMaxStamina();
    }
}
