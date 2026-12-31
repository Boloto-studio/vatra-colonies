package studio.boloto.vatracolonies.mixin.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import studio.boloto.vatracolonies.menu.LoadingTips;

/** Loading Backgrounds keeps choosing and fading the pictures; ours are drawn to fit the shape of the window. */
@Pseudo
@Mixin(targets = "dev.foxgirl.mc.loadingbackgrounds.LoadingBackgroundsKt", remap = false)
public class LoadingBackgroundsMixin {
    @Inject(method = "renderPNG", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private static void vatra$fit(Screen screen, GuiGraphics g, @Coerce Object png, float brightness, float opacity, CallbackInfo ci) {
        try {
            Class<?> c = png.getClass();
            ResourceLocation tip = (ResourceLocation) c.getMethod("getLocation").invoke(png);
            if (LoadingTips.draw(g, tip, (int) c.getMethod("getWidth").invoke(png), (int) c.getMethod("getHeight").invoke(png), screen.width, screen.height, brightness, opacity)) ci.cancel();
        } catch (ReflectiveOperationException e) {
            // another version of the mod: it draws them itself
        }
    }
}
