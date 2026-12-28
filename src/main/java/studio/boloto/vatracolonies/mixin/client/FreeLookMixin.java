package studio.boloto.vatracolonies.mixin.client;

import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import studio.boloto.vatracolonies.camera.FreeCamera;

/** Entity.turn: the mouse. */
@Mixin(value = Entity.class, remap = false)
public class FreeLookMixin {
    @Inject(method = "m_19884_", at = @At("HEAD"), cancellable = true, remap = false)
    private void vatra$turn(double x, double y, CallbackInfo info) {
        if (FreeCamera.turn((Entity) (Object) this, x, y)) info.cancel();
    }
}
