package studio.boloto.vatracolonies.mixin.client;

import com.ldtteam.blockui.PaneParams;
import com.ldtteam.blockui.controls.Button;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import studio.boloto.vatracolonies.citybook.CityButton;

/** Buttons whose layout names one of our boards are drawn by us, also the ones lists make. */
@Mixin(value = Button.class, remap = false)
public abstract class ButtonMixin {
    @Inject(method = "construct", at = @At("HEAD"), cancellable = true)
    private static void vatra$board(PaneParams params, CallbackInfoReturnable<Button> cir) {
        if (params.hasAttribute("board")) cir.setReturnValue(new CityButton(params));
    }
}
