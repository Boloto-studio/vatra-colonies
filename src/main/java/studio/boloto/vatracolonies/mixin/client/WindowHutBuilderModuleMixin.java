package studio.boloto.vatracolonies.mixin.client;

import com.minecolonies.core.client.gui.huts.WindowHutBuilderModule;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import studio.boloto.vatracolonies.menus.MenusConfig;

/** MineColonies' "Quick Guide" explains the old window's tabs and buttons, so the book opens without it. */
@Mixin(value = WindowHutBuilderModule.class, remap = false)
public abstract class WindowHutBuilderModuleMixin {
    @Shadow @Final @Mutable private boolean needGuide;

    @Inject(method = "onOpened", at = @At("HEAD"))
    private void vatra$noGuide(CallbackInfo ci) {
        if (MenusConfig.cityBook()) needGuide = false;
    }
}
