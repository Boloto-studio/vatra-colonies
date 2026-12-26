package studio.boloto.vatracolonies.mixin.spells;

import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.capabilities.magic.MagicManager;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import studio.boloto.vatracolonies.skills.MolfarEvents;

/** A held spell stops when the mana runs out, unless it's free or paid with health. */
@Mixin(value = MagicManager.class, remap = false)
public class MagicManagerMixin {
    @Redirect(method = "lambda$tick$0", at = @At(value = "INVOKE", target = "Lio/redspace/ironsspellbooks/api/magic/MagicData;getMana()F"))
    private float vatra$goOn(MagicData data, boolean regenerate, Player player) {
        return MolfarEvents.manaToGoOn(player, data.getMana(), SpellRegistry.getSpell(data.getCastingSpellId()).getManaCost(data.getCastingSpellLevel()));
    }
}
