package studio.boloto.vatracolonies.mixin.client.flight;

import com.github.alexthe666.iceandfire.client.model.ModelHippogryph;
import com.github.alexthe666.iceandfire.entity.EntityHippogryph;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import studio.boloto.vatracolonies.flight.WingPose;

/** Flying hippogryphs move by flight/Motion. */
@Pseudo
@Mixin(targets = "com.github.alexthe666.iceandfire.client.model.ModelHippogryph", remap = false)
public class HippogryphPoseMixin {
    @Inject(method = "setupAnim(Lcom/github/alexthe666/iceandfire/entity/EntityHippogryph;FFFFF)V", at = @At("RETURN"), remap = false)
    private void vatra$fly(EntityHippogryph mount, float swing, float amount, float age, float yaw, float pitch, CallbackInfo info) {
        WingPose.hippogryph((ModelHippogryph) (Object) this, mount);
    }
}
