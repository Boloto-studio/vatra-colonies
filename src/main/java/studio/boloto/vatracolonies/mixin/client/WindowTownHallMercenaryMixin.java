package studio.boloto.vatracolonies.mixin.client;

import com.ldtteam.blockui.Pane;
import com.ldtteam.blockui.controls.Image;
import com.ldtteam.blockui.views.BOWindow;
import com.minecolonies.api.colony.IColonyView;
import com.minecolonies.core.client.gui.townhall.WindowTownHallMercenary;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import studio.boloto.vatracolonies.citybook.CityLayouts;

/** The faces that show how many mercenaries would come stand in a row under the story. */
@Mixin(value = WindowTownHallMercenary.class, remap = false)
public abstract class WindowTownHallMercenaryMixin {
    @Inject(method = "<init>", at = @At("TAIL"))
    private void vatra$faces(IColonyView colony, CallbackInfo ci) {
        BOWindow window = (BOWindow) (Object) this;
        if (!CityLayouts.ours(window)) return;
        int at = 24;
        for (Object child : window.getChildren()) {
            if (child instanceof Image && ((Pane) child).getY() == 40) {
                ((Pane) child).setSize(16, 16);
                ((Pane) child).setPosition(at, 126);
                at += 22;
            }
        }
    }
}
