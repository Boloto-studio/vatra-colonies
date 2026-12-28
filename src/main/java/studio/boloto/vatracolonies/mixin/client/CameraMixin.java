package studio.boloto.vatracolonies.mixin.client;

import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import studio.boloto.vatracolonies.camera.FreeCamera;

/** Camera.setup: its own direction instead of the character's, and a distance that slides in and out. */
@Mixin(value = Camera.class, remap = false)
public class CameraMixin {
    @Redirect(method = "m_90575_", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;m_5675_(F)F", remap = false), remap = false)
    private float vatra$yaw(Entity entity, float part) {
        return FreeCamera.yaw(entity, entity.getViewYRot(part));
    }

    @Redirect(method = "m_90575_", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;m_5686_(F)F", remap = false), remap = false)
    private float vatra$pitch(Entity entity, float part) {
        return FreeCamera.pitch(entity, entity.getViewXRot(part));
    }

    @ModifyVariable(method = "m_90575_", at = @At("HEAD"), argsOnly = true, ordinal = 0, remap = false)
    private boolean vatra$outside(boolean detached) {
        return FreeCamera.outside(detached);
    }

    @ModifyArg(method = "m_90575_", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;m_90566_(D)D", remap = false), remap = false)
    private double vatra$distance(double distance) {
        return FreeCamera.distance(distance);
    }
}
