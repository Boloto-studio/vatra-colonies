package studio.boloto.vatracolonies.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import studio.boloto.vatracolonies.citizens.CitizenMoves;

/** Citizens move in a livelier way, see CitizenMoves. */
@Mixin(value = LivingEntityRenderer.class, remap = false)
public class LivingEntityRendererMixin {
    private static final String RENDER = "m_7392_(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V";

    @Inject(method = RENDER, remap = false, at = @At(value = "INVOKE", shift = At.Shift.AFTER, remap = false,
            target = "Lnet/minecraft/client/model/EntityModel;m_6973_(Lnet/minecraft/world/entity/Entity;FFFFF)V"))
    private void vatra$move(LivingEntity entity, float yaw, float partial, PoseStack pose, MultiBufferSource buffer, int light, CallbackInfo info) {
        CitizenMoves.before((EntityModel<?>) ((LivingEntityRenderer<?, ?>) (Object) this).getModel(), entity, partial);
    }

    @Inject(method = RENDER, remap = false, at = @At("RETURN"))
    private void vatra$restore(LivingEntity entity, float yaw, float partial, PoseStack pose, MultiBufferSource buffer, int light, CallbackInfo info) {
        CitizenMoves.after();
    }
}
