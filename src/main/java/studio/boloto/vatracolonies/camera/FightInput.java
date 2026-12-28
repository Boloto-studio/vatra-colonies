package studio.boloto.vatracolonies.camera;

import com.mojang.blaze3d.platform.InputConstants;
import yesman.epicfight.client.ClientEngine;
import yesman.epicfight.client.input.EpicFightKeyMappings;
import yesman.epicfight.client.world.capabilites.entitypatch.player.LocalPlayerPatch;

/** The camera's questions to Epic Fight. Only used when it's installed. */
final class FightInput {
    private FightInput() {}

    static boolean lockedOn() {
        LocalPlayerPatch player = ClientEngine.getInstance().getPlayerPatch();
        return player != null && player.isTargetLockedOn() && player.getTarget() != null;
    }

    static boolean isAttack(InputConstants.Key key) {
        return key.equals(EpicFightKeyMappings.ATTACK.getKey()) || key.equals(EpicFightKeyMappings.WEAPON_INNATE_SKILL.getKey()) || key.equals(EpicFightKeyMappings.GUARD.getKey());
    }
}
