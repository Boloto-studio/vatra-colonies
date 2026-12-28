package studio.boloto.vatracolonies.hud;

import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import io.redspace.ironsspellbooks.player.ClientMagicData;
import net.minecraft.world.entity.player.Player;

/** Only loaded when Iron's Spells is there. */
final class IronMana {
    private IronMana() {}

    /** From 0 to 1. */
    static float get(Player player) {
        double max = player.getAttributeValue(AttributeRegistry.MAX_MANA.get());
        return max <= 0 ? 0 : (float) (ClientMagicData.getPlayerMana() / max);
    }
}
