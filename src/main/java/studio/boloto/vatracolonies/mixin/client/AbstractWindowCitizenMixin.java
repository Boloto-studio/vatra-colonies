package studio.boloto.vatracolonies.mixin.client;

import com.ldtteam.blockui.views.BOWindow;
import com.minecolonies.api.colony.ICitizenDataView;
import com.minecolonies.core.client.gui.citizen.AbstractWindowCitizen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import studio.boloto.vatracolonies.citybook.CityBook;

/** A citizen's pages are a book too. */
@Mixin(value = AbstractWindowCitizen.class, remap = false)
public abstract class AbstractWindowCitizenMixin {
    @Inject(method = "<init>", at = @At("TAIL"))
    private void vatra$contents(ICitizenDataView citizen, String layout, CallbackInfo ci) {
        CityBook.fill((BOWindow) (Object) this, citizen);
    }
}
