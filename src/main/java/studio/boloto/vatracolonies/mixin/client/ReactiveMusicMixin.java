package studio.boloto.vatracolonies.mixin.client;

import circuitlord.reactivemusic.PlayerThread;
import circuitlord.reactivemusic.SongpackEntry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import studio.boloto.vatracolonies.music.BattleMusic;

/** During a battle Vatra picks the songs. Afterwards Reactive Music starts from silence, as if its last song had ended. */
@Pseudo
@Mixin(targets = "circuitlord.reactivemusic.ReactiveMusic", remap = false)
public class ReactiveMusicMixin {
    @Shadow static SongpackEntry currentEntry;
    @Shadow static int silenceTicks;
    @Shadow static int fadeOutTicks;
    @Shadow public static int additionalSilence;
    @Shadow public static PlayerThread thread;

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private static void vatra$battle(CallbackInfo ci) {
        if (thread == null || !BattleMusic.tick(thread, ((PlayerThreadAccess) thread).vatra$idle())) return;
        additionalSilence = BattleMusic.pauseAfter;
        currentEntry = null;
        silenceTicks = 0;
        fadeOutTicks = 0;
        ci.cancel();
    }
}
