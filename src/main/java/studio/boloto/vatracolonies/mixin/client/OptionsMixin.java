package studio.boloto.vatracolonies.mixin.client;

import net.minecraft.client.CameraType;
import net.minecraft.client.Options;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import studio.boloto.vatracolonies.camera.FreeCamera;

/** Options.setCameraType: the view key. */
@Mixin(value = Options.class, remap = false)
public class OptionsMixin {
    @ModifyVariable(method = "m_92157_", at = @At("HEAD"), argsOnly = true, remap = false)
    private CameraType vatra$view(CameraType to) {
        return FreeCamera.change(((Options) (Object) this).getCameraType(), to);
    }
}
