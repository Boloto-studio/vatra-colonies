package studio.boloto.vatracolonies.mixin.client.flight;

import com.github.alexthe666.iceandfire.client.model.ModelAmphithere;
import com.github.alexthe666.iceandfire.entity.EntityAmphithere;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import studio.boloto.vatracolonies.flight.WingPose;

/** Flying amphitheres move by flight/Motion. */
@Pseudo
@Mixin(targets = "com.github.alexthe666.iceandfire.client.model.ModelAmphithere", remap = false)
public class AmphitherePoseMixin {
    @Inject(method = "setupAnim(Lcom/github/alexthe666/iceandfire/entity/EntityAmphithere;FFFFF)V", at = @At("RETURN"), remap = false)
    private void vatra$fly(EntityAmphithere mount, float swing, float amount, float age, float yaw, float pitch, CallbackInfo info) {
        WingPose.amphithere((ModelAmphithere) (Object) this, mount);
    }
}
