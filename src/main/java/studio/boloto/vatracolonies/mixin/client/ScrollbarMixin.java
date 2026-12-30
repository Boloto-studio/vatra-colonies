package studio.boloto.vatracolonies.mixin.client;

import com.ldtteam.blockui.BOGuiGraphics;
import com.ldtteam.blockui.Pane;
import com.ldtteam.blockui.controls.Scrollbar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import studio.boloto.vatracolonies.citybook.CityLayouts;

/** Leather scroll bars on the book's pages. */
@Mixin(value = Scrollbar.class, remap = false)
public abstract class ScrollbarMixin {
    @Shadow protected int scrollbarBackground, scrollbarColor, scrollbarColorHighlight;

    @Inject(method = "drawSelf", at = @At("HEAD"))
    private void vatra$leather(BOGuiGraphics g, double mx, double my, CallbackInfo ci) {
        if (CityLayouts.book(((Pane) (Object) this).getWindow()) == null) return;
        scrollbarBackground = 0xFFE8CDB4;
        scrollbarColor = 0xFF936946;
        scrollbarColorHighlight = 0xFF45230F;
    }
}
