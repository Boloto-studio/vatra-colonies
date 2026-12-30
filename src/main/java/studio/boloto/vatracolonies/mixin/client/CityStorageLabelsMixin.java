package studio.boloto.vatracolonies.mixin.client;

import com.minecolonies.core.client.gui.containers.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import studio.boloto.vatracolonies.citybook.CityStorage;
import studio.boloto.vatracolonies.menus.MenusConfig;

/** The names on those things. */
@Mixin({WindowRack.class, WindowBuildingInventory.class, WindowGrave.class, WindowCitizenInventory.class, WindowCrafting.class})
public abstract class CityStorageLabelsMixin {
    // renderLabels
    @Inject(method = "m_280003_(Lnet/minecraft/client/gui/GuiGraphics;II)V", at = @At("HEAD"), cancellable = true, remap = false)
    private void vatra$names(GuiGraphics g, int mouseX, int mouseY, CallbackInfo ci) {
        if (!MenusConfig.cityItems()) return;
        CityStorage.labels(g, (AbstractContainerScreen<?>) (Object) this);
        ci.cancel();
    }
}
