package studio.boloto.vatracolonies.mixin.epicfight;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import yesman.epicfight.events.EntityEvents;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;
import yesman.epicfight.world.entity.eventlistener.PlayerEvent;
import yesman.epicfight.world.entity.eventlistener.PlayerEventListener;

/** Machines act as a pretend player that Epic Fight knows nothing about. When one of them shot something, the game crashed. */
@Mixin(value = EntityEvents.class, remap = false)
public class EntityEventsMixin {
    @Redirect(method = {"attackEvent", "hurtEvent", "damageEvent"}, at = @At(value = "INVOKE", target = "Lyesman/epicfight/world/capabilities/entitypatch/player/ServerPlayerPatch;getEventListener()Lyesman/epicfight/world/entity/eventlistener/PlayerEventListener;"), remap = false)
    private static PlayerEventListener vatra$listener(ServerPlayerPatch player) {
        return player == null ? null : player.getEventListener();
    }

    @Redirect(method = {"attackEvent", "hurtEvent", "damageEvent"}, at = @At(value = "INVOKE", target = "Lyesman/epicfight/world/entity/eventlistener/PlayerEventListener;triggerEvents(Lyesman/epicfight/world/entity/eventlistener/PlayerEventListener$EventType;Lyesman/epicfight/world/entity/eventlistener/PlayerEvent;)Z"), remap = false)
    private static <T extends PlayerEvent<?>> boolean vatra$trigger(PlayerEventListener listener, PlayerEventListener.EventType<T> type, T event) {
        return listener != null && listener.triggerEvents(type, event);
    }
}
