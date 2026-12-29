package studio.boloto.vatracolonies.hud;

import net.minecraft.world.entity.player.Player;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch;

/** Only loaded when Epic Fight is there. */
final class EpicStamina {
    private EpicStamina() {}

    /** What is left and the most, in tenths of Epic Fight's points: 150 for a player without skills. */
    static int[] numbers(Player player) {
        PlayerPatch<?> patch = EpicFightCapabilities.getEntityPatch(player, PlayerPatch.class);
        return patch == null ? null : new int[]{Math.round(patch.getStamina() * 10), Math.round(patch.getMaxStamina() * 10)};
    }

    /** From 0 to 1. */
    static float get(Player player) {
        PlayerPatch<?> patch = EpicFightCapabilities.getEntityPatch(player, PlayerPatch.class);
        return patch == null || patch.getMaxStamina() <= 0 ? 1 : patch.getStamina() / patch.getMaxStamina();
    }
}
