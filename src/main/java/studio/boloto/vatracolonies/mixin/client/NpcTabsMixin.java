package studio.boloto.vatracolonies.mixin.client;

import net.minecraftforge.client.event.ScreenEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import studio.boloto.vatracolonies.menus.BookTabs;

/** Custom NPCs' grey tabs above the inventory, which ours replace. */
@Pseudo
@Mixin(targets = "noppes.npcs.client.ClientEventHandler", remap = false)
public class NpcTabsMixin {
    @Inject(method = "guiPostInit", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void vatra$noTabs(ScreenEvent.Init.Post event, CallbackInfo info) {
        if (BookTabs.on()) info.cancel();
    }
}
