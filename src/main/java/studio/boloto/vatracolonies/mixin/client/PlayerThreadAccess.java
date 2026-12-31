package studio.boloto.vatracolonies.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Invoker;

@Pseudo
@Mixin(targets = "circuitlord.reactivemusic.PlayerThread", remap = false)
public interface PlayerThreadAccess {
    @Invoker(value = "notQueuedOrPlaying", remap = false)
    boolean vatra$idle();
}
