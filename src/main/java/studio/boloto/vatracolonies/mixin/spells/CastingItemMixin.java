package studio.boloto.vatracolonies.mixin.spells;

import io.redspace.ironsspellbooks.item.CastingItem;
import io.redspace.ironsspellbooks.player.ClientMagicData;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import studio.boloto.vatracolonies.skills.SkillAttributes;

/** Blood Price with a staff: the player's own game must not refuse the spell. The server decides. */
@Mixin(value = CastingItem.class, remap = false)
public class CastingItemMixin {
    @Redirect(method = "m_7203_", at = @At(value = "INVOKE", target = "Lio/redspace/ironsspellbooks/player/ClientMagicData;getPlayerMana()I"))
    private int vatra$bloodPrice(Level level, Player player, InteractionHand hand) {
        return SkillAttributes.extra(player, SkillAttributes.BLOOD_PRICE) > 0 ? Integer.MAX_VALUE : ClientMagicData.getPlayerMana();
    }
}
