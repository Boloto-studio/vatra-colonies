package studio.boloto.vatracolonies.mixin.client;

import com.ldtteam.blockui.views.BOWindow;
import com.minecolonies.api.colony.ICitizenDataView;
import com.minecolonies.core.client.gui.WindowInteraction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import studio.boloto.vatracolonies.citybook.CityParts;

/** Shows who is talking. */
@Mixin(value = WindowInteraction.class, remap = false)
public abstract class WindowInteractionMixin {
    @Inject(method = "<init>", at = @At("TAIL"))
    private void vatra$face(ICitizenDataView citizen, CallbackInfo ci) {
        if (((BOWindow) (Object) this).findPaneByID("vatra-face") instanceof CityParts.Face face) face.citizen = citizen;
    }
}
