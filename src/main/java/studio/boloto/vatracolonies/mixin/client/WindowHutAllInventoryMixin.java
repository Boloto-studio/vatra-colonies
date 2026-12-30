package studio.boloto.vatracolonies.mixin.client;

import com.ldtteam.blockui.views.BOWindow;
import com.minecolonies.api.colony.buildings.views.IBuildingView;
import com.minecolonies.core.Network;
import com.minecolonies.core.client.gui.AbstractWindowSkeleton;
import com.minecolonies.core.client.gui.WindowHutAllInventory;
import com.minecolonies.core.network.messages.server.colony.OpenInventoryMessage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import studio.boloto.vatracolonies.citybook.CityBook;

/** The list of everything a building stores is the book's Storage page, and opens the building's chest. */
@Mixin(value = WindowHutAllInventory.class, remap = false)
public abstract class WindowHutAllInventoryMixin {
    @Inject(method = "<init>", at = @At("TAIL"))
    private void vatra$contents(IBuildingView building, BOWindow previous, CallbackInfo ci) {
        ((AbstractWindowSkeleton) (Object) this).registerButton("inventory", () -> Network.getNetwork().sendToServer(new OpenInventoryMessage(building)));
        CityBook.fill((BOWindow) (Object) this, building);
    }
}
