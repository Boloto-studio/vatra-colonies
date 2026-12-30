package studio.boloto.vatracolonies.mixin.npcs;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import noppes.npcs.controllers.PlayerQuestController;
import noppes.npcs.controllers.data.Quest;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import studio.boloto.vatracolonies.party.PartyQuests;

@Mixin(value = PlayerQuestController.class, remap = false)
public abstract class PlayerQuestControllerMixin {
    @Inject(method = "setQuestFinished", at = @At("TAIL"))
    private static void vatra$forTheParty(Quest quest, Player player, CallbackInfo info) {
        if (player instanceof ServerPlayer server) PartyQuests.finished(server, quest);
    }
}
