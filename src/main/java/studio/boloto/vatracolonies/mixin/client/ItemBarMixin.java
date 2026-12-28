package studio.boloto.vatracolonies.mixin.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * GuiGraphics.renderItemDecorations: the durability bar and the cooldown shade remember their depth, like the item and its
 * count do. Without it the chest's lid from the interface pack, drawn right after, covered most of the bar.
 */
@Mixin(value = GuiGraphics.class, remap = false)
public class ItemBarMixin {
    @Redirect(method = "m_280302_", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;m_285944_(Lnet/minecraft/client/renderer/RenderType;IIIII)V", remap = false), remap = false)
    private void vatra$bar(GuiGraphics graphics, RenderType type, int x1, int y1, int x2, int y2, int color) {
        graphics.fill(RenderType.gui(), x1, y1, x2, y2, 190, color);
    }
}
