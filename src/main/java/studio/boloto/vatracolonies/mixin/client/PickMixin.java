package studio.boloto.vatracolonies.mixin.client;

import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import studio.boloto.vatracolonies.camera.FreeCamera;

/** GameRenderer.pick: what is under the crosshair. */
@Mixin(value = GameRenderer.class, remap = false)
public class PickMixin {
    @Inject(method = "m_109087_", at = @At("HEAD"), remap = false)
    private void vatra$before(float part, CallbackInfo info) {
        FreeCamera.beforePick();
    }

    @Inject(method = "m_109087_", at = @At("RETURN"), remap = false)
    private void vatra$after(float part, CallbackInfo info) {
        FreeCamera.afterPick();
    }
}
