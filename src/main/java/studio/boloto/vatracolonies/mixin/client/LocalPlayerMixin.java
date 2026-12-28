package studio.boloto.vatracolonies.mixin.client;

import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import studio.boloto.vatracolonies.fighting.Stamina;

/** LocalPlayer.hasEnoughFoodToStartSprinting, which both allows and ends a sprint: stamina counts like hunger. */
@Mixin(value = LocalPlayer.class, remap = false)
public class LocalPlayerMixin {
    @Inject(method = "m_255269_", at = @At("RETURN"), cancellable = true, remap = false)
    private void vatra$tired(CallbackInfoReturnable<Boolean> result) {
        if (result.getReturnValueZ() && Stamina.tired((LocalPlayer) (Object) this)) result.setReturnValue(false);
    }
}
