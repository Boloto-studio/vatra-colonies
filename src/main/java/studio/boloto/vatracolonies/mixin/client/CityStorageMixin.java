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

/** Racks, chests, graves, citizens' bags and recipe teaching look like the things they are, not like grey panels. */
@Mixin({WindowRack.class, WindowBuildingInventory.class, WindowGrave.class, WindowCitizenInventory.class, WindowCrafting.class, WindowFurnaceCrafting.class, WindowBrewingstandCrafting.class})
public abstract class CityStorageMixin {
    // renderBg
    @Inject(method = "m_7286_(Lnet/minecraft/client/gui/GuiGraphics;FII)V", at = @At("HEAD"), cancellable = true, remap = false)
    private void vatra$things(GuiGraphics g, float partial, int mouseX, int mouseY, CallbackInfo ci) {
        if (!MenusConfig.cityItems()) return;
        CityStorage.draw(g, (AbstractContainerScreen<?>) (Object) this, mouseX, mouseY);
        ci.cancel();
    }
}
