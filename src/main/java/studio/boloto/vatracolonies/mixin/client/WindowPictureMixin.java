package studio.boloto.vatracolonies.mixin.client;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import studio.boloto.vatracolonies.guide.Beside;

/**
 * Beside the crafting guide the window moves over. The resource pack's shader draws a window's picture in the middle of the screen wherever the
 * window is, so the picture is drawn as if nothing had moved, with the whole view shifted instead.
 */
@Mixin(AbstractContainerScreen.class)
public abstract class WindowPictureMixin {
    @Shadow(remap = false) protected int f_97735_; // leftPos
    @Unique private int vatra$moved;

    @Inject(method = "m_88315_", at = @At(value = "INVOKE", remap = false,
            target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;m_7286_(Lnet/minecraft/client/gui/GuiGraphics;FII)V"), remap = false, require = 0)
    private void vatra$before(GuiGraphics g, int mouseX, int mouseY, float partial, CallbackInfo ci) {
        vatra$moved = Beside.moved((AbstractContainerScreen<?>) (Object) this);
        if (vatra$moved == 0) return;
        g.flush();
        f_97735_ -= vatra$moved;
        RenderSystem.getModelViewStack().pushPose();
        RenderSystem.getModelViewStack().translate(vatra$moved, 0, 0);
        RenderSystem.applyModelViewMatrix();
    }

    @Inject(method = "m_88315_", at = @At(value = "INVOKE", remap = false, shift = At.Shift.AFTER,
            target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;m_7286_(Lnet/minecraft/client/gui/GuiGraphics;FII)V"), remap = false, require = 0)
    private void vatra$after(GuiGraphics g, int mouseX, int mouseY, float partial, CallbackInfo ci) {
        if (vatra$moved == 0) return;
        g.flush();
        f_97735_ += vatra$moved;
        RenderSystem.getModelViewStack().popPose();
        RenderSystem.applyModelViewMatrix();
        vatra$moved = 0;
    }
}
