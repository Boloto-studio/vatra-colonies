package studio.boloto.vatracolonies.mixin.client.flight;

import com.github.alexthe666.citadel.client.model.TabulaModel;
import com.github.alexthe666.iceandfire.client.model.util.EnumDragonPoses;
import com.github.alexthe666.iceandfire.entity.EntityDragonBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import studio.boloto.vatracolonies.flight.WingPose;

/** Flying dragons move by flight/Motion. */
@Pseudo
@Mixin(targets = "com.github.alexthe666.iceandfire.client.model.animator.DragonTabulaModelAnimator", remap = false)
public abstract class DragonPoseMixin {
    @Shadow
    protected abstract TabulaModel getModel(EnumDragonPoses pose);

    @Inject(method = "setRotationAngles(Lcom/github/alexthe666/citadel/client/model/TabulaModel;Lcom/github/alexthe666/iceandfire/entity/EntityDragonBase;FFFFFF)V", at = @At("RETURN"), remap = false)
    private void vatra$fly(TabulaModel model, EntityDragonBase dragon, float swing, float amount, float age, float yaw, float pitch, float scale, CallbackInfo info) {
        WingPose.dragon(model, dragon, getModel(EnumDragonPoses.FLYING_POSE), getModel(EnumDragonPoses.DIVING_POSE));
    }
}
