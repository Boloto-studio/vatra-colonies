package studio.boloto.vatracolonies.mixin.client;

import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.server.packs.resources.ReloadInstance;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import studio.boloto.vatracolonies.menu.LoadingLogo;

/** Shows Vatra's logo instead of Forge's start-up screen, once the game itself is drawing. */
@Pseudo
@Mixin(targets = "net.minecraftforge.client.loading.ForgeLoadingOverlay", remap = false)
public class ForgeLoadingOverlayMixin {
    @Shadow @Final private ReloadInstance reload;
    @Shadow private long fadeOutStart;
    @Unique private float vatra$alpha = 1f;

    // Taken before Forge's part: its last frame builds the main menu, which takes seconds, and the logo has to stay up through that
    @Inject(method = "m_88315_", at = @At("HEAD"), remap = false, require = 0)
    private void vatra$time(GuiGraphics graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        // the same timing as Forge's: full for a second, then a second of fading
        float fade = fadeOutStart > -1L ? (Util.getMillis() - fadeOutStart) / 1000f : -1f;
        vatra$alpha = 1f - Mth.clamp(fade - 1f, 0f, 1f);
    }

    // render(graphics, mouseX, mouseY, partialTick). Right after Forge's picture, not at the end: the game shows the screen once more while it builds the menu
    @Inject(method = "m_88315_", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/BufferUploader;m_231202_(Lcom/mojang/blaze3d/vertex/BufferBuilder$RenderedBuffer;)V", ordinal = 1, shift = At.Shift.AFTER, remap = false), remap = false, require = 0)
    private void vatra$logo(GuiGraphics graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        LoadingLogo.draw(graphics, reload.getActualProgress(), vatra$alpha);
    }
}
