package studio.boloto.vatracolonies.mixin.client;

import java.io.InputStream;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Vatra's own song list replaces Reactive Music's. A song that isn't in Vatra's folder now comes from the mod itself, so its music keeps playing. */
@Pseudo
@Mixin(targets = "circuitlord.reactivemusic.SongLoader", remap = false)
public class SongLoaderMixin {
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
