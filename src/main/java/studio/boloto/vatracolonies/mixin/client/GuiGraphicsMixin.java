package studio.boloto.vatracolonies.mixin.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import studio.boloto.vatracolonies.screenart.ScreenArt;

@Mixin(GuiGraphics.class)
public class GuiGraphicsMixin {
    // blit(texture, x, y, u, v, width, height), by its name in the finished game
    @Inject(method = "m_280218_(Lnet/minecraft/resources/ResourceLocation;IIIIII)V", at = @At("HEAD"), cancellable = true, remap = false)
    private void vatra$screenArt(ResourceLocation texture, int x, int y, int u, int v, int w, int h, CallbackInfo ci) {
        if (ScreenArt.draw((GuiGraphics) (Object) this, texture, x, y, u, v, w, h)) ci.cancel();
    }
}
