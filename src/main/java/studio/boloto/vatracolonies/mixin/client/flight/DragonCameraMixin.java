package studio.boloto.vatracolonies.mixin.client.flight;

import net.minecraftforge.client.event.ViewportEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import studio.boloto.vatracolonies.camera.MountView;

/** Ice and Fire moves the camera back from a dragon in steps, with a key. Ours already stands where the whole dragon fits. */
@Pseudo
@Mixin(targets = "com.github.alexthe666.iceandfire.event.ClientEvents", remap = false)
public class DragonCameraMixin {
    @Inject(method = "onCameraSetup", at = @At("HEAD"), cancellable = true, remap = false)
    private void vatra$stay(ViewportEvent.ComputeCameraAngles event, CallbackInfo info) {
        if (MountView.on()) info.cancel();
    }
}
