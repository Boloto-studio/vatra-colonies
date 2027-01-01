package studio.boloto.vatracolonies.deck;

import yesman.epicfight.client.ClientEngine;
import yesman.epicfight.client.world.capabilites.entitypatch.player.LocalPlayerPatch;

/** Only used when Epic Fight is there. */
final class FightNow {
    private FightNow() {}

    static boolean battle() {
        LocalPlayerPatch player = ClientEngine.getInstance().getPlayerPatch();
        return player != null && player.isBattleMode();
    }
}
