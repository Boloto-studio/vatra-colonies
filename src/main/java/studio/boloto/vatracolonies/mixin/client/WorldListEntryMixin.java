package studio.boloto.vatracolonies.mixin.client;

import net.minecraft.client.gui.screens.worldselection.WorldSelectionList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import studio.boloto.vatracolonies.menu.DepartureScreen;

/** The world list shows "Reading world data" before it opens a world, so the walk-off has to start before that. */
@Mixin(WorldSelectionList.WorldListEntry.class)
public abstract class WorldListEntryMixin {
    // loadWorld
    @Shadow(remap = false)
    private void m_101744_() {}

    @Inject(method = "m_101744_", at = @At("HEAD"), cancellable = true, remap = false)
    private void vatra$walkOff(CallbackInfo ci) {
        if (DepartureScreen.holdUp(this::m_101744_)) ci.cancel();
    }
}
