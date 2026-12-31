package studio.boloto.vatracolonies.mixin.client.flight;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import studio.boloto.vatracolonies.flight.FlightView;

/** render(Entity, x, y, z, yaw, partialTick, PoseStack, MultiBufferSource, light): riders lean with their mount here, because Epic Fight draws players its own way. */
@Mixin(value = EntityRenderDispatcher.class, remap = false)
public class RiderLeanMixin {
    private static final String RENDER = "m_114384_(Lnet/minecraft/world/entity/Entity;DDDFFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V";

    @Inject(method = RENDER, at = @At("HEAD"), remap = false)
    private void vatra$lean(Entity entity, double x, double y, double z, float yaw, float part, PoseStack pose, MultiBufferSource buffers, int light, CallbackInfo info) {
        pose.pushPose();
        FlightView.leanRider(entity, pose, x, y, z, part);
    }

    @Inject(method = RENDER, at = @At("RETURN"), remap = false)
    private void vatra$back(Entity entity, double x, double y, double z, float yaw, float part, PoseStack pose, MultiBufferSource buffers, int light, CallbackInfo info) {
        pose.popPose();
    }
}
