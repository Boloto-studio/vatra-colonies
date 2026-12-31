package studio.boloto.vatracolonies.mixin.client;

import circuitlord.reactivemusic.PlayerThread;
import circuitlord.reactivemusic.ReactiveMusic;
import circuitlord.reactivemusic.SongpackZip;
import circuitlord.reactivemusic.entries.RMRuntimeEntry;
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
    @Shadow static RMRuntimeEntry currentEntry;
    @Shadow static String currentSong;
    @Shadow static int waitForStopTicks;
    @Shadow static int waitForNewSongTicks;
    @Shadow static int fadeOutTicks;
    @Shadow public static SongpackZip currentSongpack;
    @Shadow public static PlayerThread thread;

    @Shadow
    public static int getMusicDelay(SongpackZip pack) {
        throw new AssertionError();
    }

    @Inject(method = "newTick", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private static void vatra$battle(CallbackInfo ci) {
        // the mod would halve a new player's master volume once
        if (ReactiveMusic.config != null) ReactiveMusic.config.hasForcedInitialVolume = true;
        if (thread == null || currentSongpack == null || !BattleMusic.tick(thread, ((PlayerThreadAccess) thread).vatra$idle())) return;
        currentEntry = null;
        currentSong = null;
        waitForStopTicks = 0;
        fadeOutTicks = 0;
        // the next calm song comes when this counter reaches the usual pause
        waitForNewSongTicks = getMusicDelay(currentSongpack) - BattleMusic.pauseAfter;
        ci.cancel();
    }
}
