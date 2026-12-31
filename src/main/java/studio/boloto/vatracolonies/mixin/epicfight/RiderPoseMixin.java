package studio.boloto.vatracolonies.mixin.epicfight;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import studio.boloto.vatracolonies.flight.RiderPose;
import yesman.epicfight.api.animation.Pose;
import yesman.epicfight.api.model.Armature;
import yesman.epicfight.client.renderer.patched.entity.PatchedEntityRenderer;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;

/** Riders of flying creatures hold on, see flight/RiderPose. */
@Mixin(value = PatchedEntityRenderer.class, remap = false)
public class RiderPoseMixin {
    @ModifyVariable(method = "getPoseMatrices", at = @At(value = "INVOKE", target = "Lyesman/epicfight/api/model/Armature;getPoseAsTransformMatrix(Lyesman/epicfight/api/animation/Pose;Z)[Lyesman/epicfight/api/utils/math/OpenMatrix4f;"), remap = false)
    private Pose vatra$hold(Pose pose, LivingEntityPatch<?> patch, Armature armature, float part, boolean bound) {
        return RiderPose.hold(pose, (LivingEntity) patch.getOriginal(), part);
    }
}
