package studio.boloto.vatracolonies.mixin.client;

import com.mojang.blaze3d.platform.Window;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import studio.boloto.vatracolonies.menus.AutoSize;

/** Window.calculateScale: the automatic interface size (0) is ours. In here and not where Minecraft asks for it, because FancyMenu asks again for every screen. */
@Mixin(value = Window.class, remap = false)
public class AutoSizeMixin {
    @Inject(method = "m_85385_", at = @At("HEAD"), cancellable = true, remap = false)
    private void vatra$size(int setting, boolean evenOnly, CallbackInfoReturnable<Integer> info) {
        Window window = (Window) (Object) this;
        if (setting == 0) info.setReturnValue(AutoSize.of(window.getWidth(), window.getHeight(), evenOnly));
    }
}
