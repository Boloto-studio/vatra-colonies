package studio.boloto.vatracolonies.mixin.client.flight;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import studio.boloto.vatracolonies.flight.FlightView;

/** setupRotations(LivingEntity, PoseStack, float, float, float): flying mounts and their riders lean, see FlightView. */
@Mixin(value = LivingEntityRenderer.class, remap = false)
public class LeanMixin {
    @Inject(method = "m_7523_(Lnet/minecraft/world/entity/LivingEntity;Lcom/mojang/blaze3d/vertex/PoseStack;FFF)V", at = @At("HEAD"), remap = false)
    private void vatra$lean(LivingEntity entity, PoseStack pose, float age, float yaw, float part, CallbackInfo info) {
        FlightView.lean(entity, pose, part);
    }
}
