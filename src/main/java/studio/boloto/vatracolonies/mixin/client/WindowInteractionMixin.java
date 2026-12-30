package studio.boloto.vatracolonies.mixin.client;

import com.ldtteam.blockui.Pane;
import com.ldtteam.blockui.views.BOWindow;
import com.ldtteam.blockui.views.View;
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

    /** All answers in one size, two in a row. MineColonies makes long ones twice as high. */
    @Inject(method = "setupInteraction", at = @At("TAIL"))
    private void vatra$answers(CallbackInfo ci) {
        if (!(((BOWindow) (Object) this).findPaneByID("responseOptions") instanceof View box) || box.getWidth() < 400) return;
        int count = box.getChildren().size(), across = count > 6 ? 3 : 2, wide = (box.getWidth() - 8 * (across - 1)) / across;
        for (int k = 0; k < count; k++) {
            Pane answer = (Pane) box.getChildren().get(k);
            answer.setSize(wide, 20);
            answer.setPosition(k % across * (wide + 8), k / across * 25);
        }
    }
}
