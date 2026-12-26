package studio.boloto.vatracolonies.mixin.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import studio.boloto.vatracolonies.menu.MenuScene;

/** Keeps the camp visible behind the menus opened from the title screen, in place of the dirt. */
@Mixin(Screen.class)
public class ScreenMixin {
    // renderDirtBackground(graphics)
    @Inject(method = "m_280039_", at = @At("HEAD"), cancellable = true, remap = false)
    private void vatra$campBehindMenus(GuiGraphics g, CallbackInfo ci) {
        if (MenuScene.drawBehind((Screen) (Object) this, g)) ci.cancel();
    }
}
