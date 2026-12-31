package studio.boloto.vatracolonies.mixin.client;

import circuitlord.reactivemusic.SongpackEventType;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import studio.boloto.vatracolonies.music.Places;

import java.util.Map;

/** Snow on the ground counts as SNOW, and BIOMETAG also knows Minecraft's own groups of biomes. */
@Pseudo
@Mixin(targets = "circuitlord.reactivemusic.SongPicker", remap = false)
public class SongPickerMixin {
    @Shadow public static Map<SongpackEventType, Boolean> songpackEventMap;
    @Shadow public static Map<TagKey<Biome>, Boolean> biomeTagEventMap;

    @Inject(method = "tickEventMap", at = @At("TAIL"), remap = false, require = 0)
    private static void vatra$places(CallbackInfo ci) {
        Places.add(songpackEventMap, biomeTagEventMap);
    }
}
