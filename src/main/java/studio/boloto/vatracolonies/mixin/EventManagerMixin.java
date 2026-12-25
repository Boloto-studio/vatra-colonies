package studio.boloto.vatracolonies.mixin;

import com.minecolonies.api.colony.IColony;
import com.minecolonies.core.colony.managers.EventManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * MineColonies sends a new raid to players before it counts as active, and nothing when it becomes active.
 * Players then don't know the city is under attack until something else in it changes. This sends it right away.
 */
@Mixin(value = EventManager.class, remap = false)
public abstract class EventManagerMixin {
    @Unique
    private boolean vatra$wasRaided;

    @Inject(method = "onColonyTick", at = @At("TAIL"))
    private void vatra$sendRaidState(IColony colony, CallbackInfo ci) {
        boolean raided = colony.getRaiderManager().isRaided();
        if (raided == vatra$wasRaided) return;
        vatra$wasRaided = raided;
        colony.markDirty();
    }
}
