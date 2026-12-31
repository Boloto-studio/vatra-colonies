package studio.boloto.vatracolonies.mixin.client;

import circuitlord.reactivemusic.SongpackEventType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import studio.boloto.vatracolonies.music.Places;

import java.util.Map;

/** Snow, deserts and rivers get their own songs. */
@Pseudo
@Mixin(targets = "circuitlord.reactivemusic.SongPicker", remap = false)
public class SongPickerMixin {
    @Shadow public static Map<SongpackEventType, Boolean> eventMap;

    @Inject(method = "tickEventMap", at = @At("TAIL"), remap = false, require = 0)
    private static void vatra$places(CallbackInfo ci) {
        Places.add(eventMap);
    }
}
