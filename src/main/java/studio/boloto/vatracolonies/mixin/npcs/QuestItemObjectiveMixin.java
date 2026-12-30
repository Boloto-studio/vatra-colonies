package studio.boloto.vatracolonies.mixin.npcs;

import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import noppes.npcs.quests.QuestItem;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import studio.boloto.vatracolonies.party.PartyQuests;

@Mixin(targets = "noppes.npcs.quests.QuestItem$QuestItemObjective", remap = false)
public abstract class QuestItemObjectiveMixin {
    @Shadow @Final private Player player;
    @Shadow @Final private ItemStack questItem;
    @Shadow(aliases = "this$0") @Final QuestItem this$0;

    @Inject(method = "getProgress", at = @At("HEAD"), cancellable = true)
    private void vatra$allBags(CallbackInfoReturnable<Integer> info) {
        if (!(player instanceof ServerPlayer server)) return;
        List<ServerPlayer> bags = PartyQuests.bags(server, this$0.questId);
        if (bags.size() > 1) info.setReturnValue(Math.min(questItem.getCount(), PartyQuests.count(bags, questItem, this$0)));
    }

    @Inject(method = "isCompleted", at = @At("HEAD"), cancellable = true)
    private void vatra$allBagsDone(CallbackInfoReturnable<Boolean> info) {
        if (!(player instanceof ServerPlayer server)) return;
        List<ServerPlayer> bags = PartyQuests.bags(server, this$0.questId);
        if (bags.size() > 1) info.setReturnValue(PartyQuests.count(bags, questItem, this$0) >= questItem.getCount());
    }
}
