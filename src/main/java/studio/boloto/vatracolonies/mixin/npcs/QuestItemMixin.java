package studio.boloto.vatracolonies.mixin.npcs;

import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import noppes.npcs.quests.QuestInterface;
import noppes.npcs.quests.QuestItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import studio.boloto.vatracolonies.party.PartyQuests;

/** For a party the things in all bags count, and they are taken only once. */
@Mixin(value = QuestItem.class, remap = false)
public abstract class QuestItemMixin extends QuestInterface {
    @Inject(method = "isCompleted", at = @At("HEAD"), cancellable = true)
    private void vatra$allBags(Player player, CallbackInfoReturnable<Boolean> info) {
        if (!(player instanceof ServerPlayer server)) return;
        List<ServerPlayer> bags = PartyQuests.bags(server, questId);
        if (bags.size() > 1) info.setReturnValue(PartyQuests.complete(bags, (QuestItem) (Object) this));
    }

    @Inject(method = "handleComplete", at = @At("HEAD"), cancellable = true)
    private void vatra$takeOnce(Player player, CallbackInfo info) {
        if (!(player instanceof ServerPlayer server)) return;
        List<ServerPlayer> bags = PartyQuests.bags(server, questId);
        if (!PartyQuests.given(player)) {
            if (bags.size() < 2) return;
            PartyQuests.take(bags, (QuestItem) (Object) this);
        }
        info.cancel();
    }
}
