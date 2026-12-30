package studio.boloto.vatracolonies.mixin.client;

import circuitlord.reactivemusic.SongResource;
import java.io.InputStream;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import studio.boloto.vatracolonies.music.SoundtrackPlayer;

/** Vatra's own song list replaces Reactive Music's. A song that isn't in Vatra's folder now comes from the mod itself, so its music keeps playing.
 *  Names that start with "minecraft/" are songs of Minecraft's own soundtrack. */
@Pseudo
@Mixin(targets = "circuitlord.reactivemusic.SongLoader", remap = false)
public class SongLoaderMixin {
    @Inject(method = "getStream", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private static void vatra$soundtrack(String song, CallbackInfoReturnable<SongResource> result) {
        if (song == null || !song.startsWith(SoundtrackPlayer.PREFIX)) return;
        SongResource found = new SongResource();
        found.inputStream = SoundtrackPlayer.open(song);
        result.setReturnValue(found);
    }

    @Inject(method = "getStream", at = @At("RETURN"), remap = false, require = 0)
    private static void vatra$builtIn(String song, CallbackInfoReturnable<Object> result) {
        Object found = result.getReturnValue();
        if (found == null) return;
        try {
            var stream = found.getClass().getField("inputStream");
            if (stream.get(found) != null) return;
            InputStream builtIn = found.getClass().getResourceAsStream("/musicpack/music/" + song + ".mp3");
            if (builtIn != null) stream.set(found, builtIn);
        } catch (ReflectiveOperationException e) {
            // another version of the mod: leave it alone
        }
    }
}
