package studio.boloto.vatracolonies.mixin.client;

import com.ldtteam.blockui.Pane;
import com.ldtteam.blockui.controls.Text;
import com.ldtteam.blockui.views.BOWindow;
import com.minecolonies.core.client.gui.citizen.HappinessWindowCitizen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import studio.boloto.vatracolonies.citybook.CityLayouts;

/** MineColonies puts the reasons for a mood at fixed places on its own paper; this moves them to the book's right page. */
@Mixin(value = HappinessWindowCitizen.class, remap = false)
public abstract class HappinessWindowCitizenMixin {
    @Inject(method = "onOpened", at = @At("TAIL"))
    private void vatra$rightPage(CallbackInfo ci) {
        BOWindow window = (BOWindow) (Object) this;
        if (CityLayouts.book(window) == null) return;
        for (Pane pane : window.getChildren()) {
            boolean face = pane.getX() == 45, words = pane.getX() == 70;
            if (!face && !words || pane.getY() < 62 || !pane.getID().isEmpty()) continue;
            pane.setPosition(face ? 260 : 278, 98 + (pane.getY() - 62) / 12 * 16);
            if (pane instanceof Text text) {
                text.setSize(188, 11);
                text.setColors(0x45230F);
            }
        }
    }
}
