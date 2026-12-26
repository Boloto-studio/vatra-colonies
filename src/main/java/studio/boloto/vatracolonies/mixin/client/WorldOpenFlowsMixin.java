package studio.boloto.vatracolonies.mixin.client;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.WorldOpenFlows;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import studio.boloto.vatracolonies.menu.DepartureScreen;

/** The character on the menu walks off before a world opens. FancyMenu's "Continue" button ends up here. */
@Mixin(WorldOpenFlows.class)
public class WorldOpenFlowsMixin {
    // loadLevel
    @Inject(method = "m_233133_", at = @At("HEAD"), cancellable = true, remap = false)
    private void vatra$walkOff(Screen parent, String world, CallbackInfo ci) {
        if (DepartureScreen.holdUp(() -> ((WorldOpenFlows) (Object) this).loadLevel(parent, world))) ci.cancel();
    }
}
