package studio.boloto.vatracolonies.hud;

import net.minecraft.world.entity.player.Player;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch;

/** Only loaded when Epic Fight is there. */
final class EpicStamina {
    private EpicStamina() {}

    /** From 0 to 1. */
    static float get(Player player) {
        PlayerPatch<?> patch = EpicFightCapabilities.getEntityPatch(player, PlayerPatch.class);
        return patch == null || patch.getMaxStamina() <= 0 ? 1 : patch.getStamina() / patch.getMaxStamina();
    }
}
