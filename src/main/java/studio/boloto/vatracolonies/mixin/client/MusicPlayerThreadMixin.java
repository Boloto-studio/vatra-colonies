package studio.boloto.vatracolonies.mixin.client;

import java.io.InputStream;
import rm_javazoom.jl.decoder.JavaLayerException;
import rm_javazoom.jl.player.advanced.AdvancedPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import studio.boloto.vatracolonies.music.SoundtrackPlayer;

/** Reactive Music only plays MP3 files; Minecraft's own songs get a player that reads theirs. */
@Pseudo
@Mixin(targets = "circuitlord.reactivemusic.PlayerThread", remap = false)
public class MusicPlayerThreadMixin {
    @Redirect(method = "run", at = @At(value = "NEW", target = "(Ljava/io/InputStream;)Lrm_javazoom/jl/player/advanced/AdvancedPlayer;", remap = false), remap = false, require = 0)
    private AdvancedPlayer vatra$player(InputStream file) throws JavaLayerException {
        return SoundtrackPlayer.player(file);
    }
}
