package studio.boloto.vatracolonies.mixin.client;

import com.ldtteam.blockui.views.BOWindow;
import com.minecolonies.api.colony.buildings.views.IBuildingView;
import com.minecolonies.core.client.gui.AbstractModuleWindow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import studio.boloto.vatracolonies.citybook.CityBook;

/** The tabs at the side of a building's windows become the contents of its book. */
@Mixin(value = AbstractModuleWindow.class, remap = false)
public abstract class AbstractModuleWindowMixin {
    @Inject(method = "<init>", at = @At("TAIL"))
    private void vatra$contents(IBuildingView building, String layout, CallbackInfo ci) {
        CityBook.fill((BOWindow) (Object) this, building);
    }
}
