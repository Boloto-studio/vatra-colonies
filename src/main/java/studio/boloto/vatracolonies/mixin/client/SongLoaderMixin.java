package studio.boloto.vatracolonies.mixin.client;

import circuitlord.reactivemusic.MusicPackResource;
import java.nio.file.Files;
import java.nio.file.Path;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import studio.boloto.vatracolonies.music.SoundtrackPlayer;

/** Vatra's own song list replaces Reactive Music's. A song that isn't in Vatra's folder comes from the mod itself, so its music keeps playing.
 *  Names that start with "minecraft/" are songs of Minecraft's own soundtrack. */
@Pseudo
@Mixin(targets = "circuitlord.reactivemusic.RMSongpackLoader", remap = false)
public class SongLoaderMixin {
    @Inject(method = "getInputStream", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private static void vatra$otherSongs(Path pack, String file, boolean builtIn, CallbackInfoReturnable<MusicPackResource> result) {
        if (builtIn || pack == null || !file.startsWith("music/") || !Files.isDirectory(pack) || Files.exists(pack.resolve(file))) return;
        MusicPackResource found = new MusicPackResource();
        String song = file.substring("music/".length());
        if (song.startsWith(SoundtrackPlayer.PREFIX)) found.inputStream = SoundtrackPlayer.open(song.substring(0, song.length() - ".mp3".length()));
        else found.inputStream = MusicPackResource.class.getResourceAsStream("/musicpack/" + file);
        if (found.inputStream != null) result.setReturnValue(found);
    }
}
