package studio.boloto.vatracolonies.mixin.npcs;

import net.minecraft.world.entity.player.Player;
import noppes.npcs.packets.server.SPacketQuestCompletionCheck;
import noppes.npcs.quests.QuestInterface;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import studio.boloto.vatracolonies.party.PartyQuests;

/** When one of a party has handed a quest in, the others get its end without having to do it again. */
@Mixin(value = SPacketQuestCompletionCheck.class, remap = false)
public abstract class CompletionCheckMixin {
    @Redirect(method = "handle", at = @At(value = "INVOKE", target = "Lnoppes/npcs/quests/QuestInterface;isCompleted(Lnet/minecraft/world/entity/player/Player;)Z"))
    private boolean vatra$given(QuestInterface quest, Player player) {
        return PartyQuests.given(player) || quest.isCompleted(player);
    }
}
