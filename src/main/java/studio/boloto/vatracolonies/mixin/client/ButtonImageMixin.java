package studio.boloto.vatracolonies.mixin.client;

import com.ldtteam.blockui.BOGuiGraphics;
import com.ldtteam.blockui.controls.ButtonImage;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import studio.boloto.vatracolonies.citybook.CityButton;
import studio.boloto.vatracolonies.citybook.CityLayouts;

/** Buttons that a window's code makes itself, such as a citizen's answers or the jobs in the hiring window, look like the others on our paper. */
@Mixin(value = ButtonImage.class, remap = false)
public abstract class ButtonImageMixin {
    @Shadow protected ResourceLocation image;

    @Inject(method = "drawSelf", at = @At("HEAD"), cancellable = true)
    private void vatra$board(BOGuiGraphics g, double mx, double my, CallbackInfo ci) {
        ButtonImage self = (ButtonImage) (Object) this;
        if (image == null || !image.getPath().contains("builderhut/builder_button") || !CityLayouts.ours(self.getWindow())) return;
        MutableComponent text = self.getText();
        boolean lit = mx >= self.getX() && mx < self.getX() + self.getWidth() && my >= self.getY() && my < self.getY() + self.getHeight();
        CityButton.board(g, false, text == null ? "" : text.getString().replaceAll("\u00a7.", ""), self.getX(), self.getY(), self.getWidth(), self.getHeight(), lit && self.isEnabled(), self.isEnabled() && !image.getPath().contains("disabled"));
        g.flush();
        ci.cancel();
    }
}
