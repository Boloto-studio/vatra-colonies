package studio.boloto.vatracolonies.mixin;

import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Distant Horizons 3.4.1 answers "no structures here" with the wrong kind of empty list, and then a piece of distant land loses its trees and lakes. */
@Pseudo
@Mixin(targets = "com.seibel.distanthorizons.common.wrappers.worldGeneration.mimicObject.WorldGenStructFeatManager_forge", remap = false)
public class DistantStructuresMixin {
    // startsForStructure(SectionPos, Structure)
    @Inject(method = "m_220504_", at = @At(value = "INVOKE", target = "Ljava/util/stream/Stream;empty()Ljava/util/stream/Stream;"), cancellable = true, remap = false, require = 0)
    private void vatra$emptyList(CallbackInfoReturnable<List<?>> result) {
        result.setReturnValue(List.of());
    }
}
