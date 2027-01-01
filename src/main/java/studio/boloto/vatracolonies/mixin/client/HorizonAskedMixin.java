package studio.boloto.vatracolonies.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import studio.boloto.vatracolonies.menus.HorizonStart;

/** Notices when Oculus reads its shaders before Distant Horizons is ready. */
@Pseudo
@Mixin(targets = "net.irisshaders.iris.compat.dh.DHCompat", remap = false)
public class HorizonAskedMixin {
    @Inject(method = "hasRenderingEnabled", at = @At("RETURN"), remap = false, require = 0)
    private static void vatra$asked(CallbackInfoReturnable<Boolean> cir) {
        HorizonStart.asked(cir.getReturnValueZ());
    }
}
