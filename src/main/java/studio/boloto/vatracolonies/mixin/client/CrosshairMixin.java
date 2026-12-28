package studio.boloto.vatracolonies.mixin.client;

import net.minecraft.client.CameraType;
import net.minecraft.client.gui.Gui;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import studio.boloto.vatracolonies.camera.FreeCamera;

/** Gui.renderCrosshair. */
@Mixin(value = Gui.class, remap = false)
public class CrosshairMixin {
    @Redirect(method = "m_280130_", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/CameraType;m_90612_()Z", remap = false), remap = false)
    private boolean vatra$crosshair(CameraType type) {
        return type.isFirstPerson() || FreeCamera.crosshair();
    }
}
