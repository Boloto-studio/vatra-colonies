package studio.boloto.vatracolonies.client;

import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import net.minecraft.client.Minecraft;
import studio.boloto.vatracolonies.skills.MolfarEvents;

/** What a spell costs the player at this computer. The server works out its own costs, also in single-player. */
public final class SpellCosts {
    private SpellCosts() {}

    public static int shown(AbstractSpell spell, int cost) {
        Minecraft game = Minecraft.getInstance();
        return game != null && game.isSameThread() && game.player != null ? Math.round(MolfarEvents.cost(game.player, spell, cost)) : cost;
    }
}
