package studio.boloto.vatracolonies.mixin.xaero;

import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import studio.boloto.vatracolonies.hud.MapRing;

/** The HUD's decoration also goes round the minimap. */
@Pseudo
@Mixin(targets = "xaero.hud.minimap.module.MinimapRenderer", remap = false)
public class MinimapRendererMixin {
    @Inject(method = "render(Lxaero/hud/minimap/module/MinimapSession;Lxaero/hud/render/module/ModuleRenderContext;Lnet/minecraft/client/gui/GuiGraphics;F)V",
            at = @At("TAIL"), require = 0, remap = false)
    private void vatra$ring(@Coerce Object session, @Coerce Object place, GuiGraphics g, float partial, CallbackInfo info) {
        MapRing.draw(place, g);
    }
}
