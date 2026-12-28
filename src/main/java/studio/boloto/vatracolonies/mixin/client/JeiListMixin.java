package studio.boloto.vatracolonies.mixin.client;

import mezz.jei.common.Internal;
import mezz.jei.common.util.ImmutableRect2i;
import mezz.jei.gui.elements.GuiIconToggleButton;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** JEI shows its lists whatever its own switch says when the key for that switch has no key, as in Vatra. Off means off, buttons included. */
@Pseudo
@Mixin(targets = "mezz.jei.gui.overlay.IngredientListOverlay", remap = false)
public abstract class JeiListMixin {
    @Shadow(remap = false) @Final private GuiIconToggleButton configButton;

    @Unique
    private static boolean vatra$off() {
        return !Internal.getClientToggleState().isOverlayEnabled();
    }

    @Inject(method = "isListDisplayed", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void vatra$hidden(CallbackInfoReturnable<Boolean> result) {
        if (vatra$off()) result.setReturnValue(false);
    }

    @Inject(method = "drawScreen", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void vatra$noButton(Minecraft minecraft, GuiGraphics g, int mouseX, int mouseY, float partial, CallbackInfo ci) {
        if (vatra$off()) ci.cancel();
    }

    /** Nothing to press where nothing is drawn. */
    @Inject(method = "onScreenPropertiesChanged", at = @At("TAIL"), remap = false, require = 0)
    private void vatra$noBounds(CallbackInfo ci) {
        if (vatra$off()) configButton.updateBounds(ImmutableRect2i.EMPTY);
    }
}
