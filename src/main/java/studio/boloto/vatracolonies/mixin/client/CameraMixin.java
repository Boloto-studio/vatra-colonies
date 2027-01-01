package studio.boloto.vatracolonies.mixin.client;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import studio.boloto.vatracolonies.camera.FreeCamera;
import studio.boloto.vatracolonies.camera.MountView;

/** Camera.setup: its own direction instead of the character's, and a distance that slides in and out. */
@Mixin(value = Camera.class, remap = false)
public abstract class CameraMixin {
    /** getPosition() and setPosition(Vec3) */
    @Shadow(remap = false)
    public abstract Vec3 m_90583_();

    @Shadow(remap = false)
    protected abstract void m_90581_(Vec3 to);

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
        float part = Minecraft.getInstance().getFrameTime();
        Vec3 focus = MountView.focus(m_90583_(), part);
        if (focus != null) m_90581_(focus);
        return FreeCamera.distance(MountView.distance(distance, part));
    }
}
