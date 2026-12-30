package studio.boloto.vatracolonies.mixin.client;

import com.ldtteam.blockui.views.BOWindow;
import com.minecolonies.api.colony.IColonyView;
import com.minecolonies.api.colony.buildings.views.IBuildingView;
import com.minecolonies.core.client.gui.WindowBuildBuilding;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import studio.boloto.vatracolonies.citybook.CitySheet;

/** Shows which building is upgraded, and to what level. */
@Mixin(value = WindowBuildBuilding.class, remap = false)
public abstract class WindowBuildBuildingMixin {
    @Inject(method = "<init>", at = @At("TAIL"))
    private void vatra$which(IColonyView colony, IBuildingView building, CallbackInfo ci) {
        if (((BOWindow) (Object) this).getChildren().get(0) instanceof CitySheet sheet) sheet.about(building);
    }
}
