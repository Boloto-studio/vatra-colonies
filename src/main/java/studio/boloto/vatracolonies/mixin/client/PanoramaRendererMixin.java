package studio.boloto.vatracolonies.mixin.client;

import net.minecraft.client.renderer.PanoramaRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import studio.boloto.vatracolonies.menu.MenuScene;

/** Puts the camp where the title screen's panorama goes. FancyMenu calls this only when a layout has no background of its own. */
@Mixin(PanoramaRenderer.class)
public class PanoramaRendererMixin {
    // render(partialTick, alpha)
    @Inject(method = "m_110003_", at = @At("HEAD"), cancellable = true, remap = false)
    private void vatra$camp(float partialTick, float alpha, CallbackInfo ci) {
        if (MenuScene.drawOnTitle()) ci.cancel();
    }
}
