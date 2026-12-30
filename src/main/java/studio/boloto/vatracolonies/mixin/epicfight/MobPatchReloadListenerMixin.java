package studio.boloto.vatracolonies.mixin.epicfight;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import yesman.epicfight.api.data.reloader.MobPatchReloadListener;
import yesman.epicfight.network.server.SPDatapackSync;

/**
 * After /reload Epic Fight sends every player its creatures' moves without what only the server needs. In single player the game is both,
 * so the full list was replaced by the short one and the next hit on a soldier crashed the game. The game already has the full list there.
 */
@Mixin(value = MobPatchReloadListener.class, remap = false)
public class MobPatchReloadListenerMixin {
    @Inject(method = "processServerPacket", at = @At("HEAD"), cancellable = true)
    private static void vatra$keepTheFullList(SPDatapackSync packet, CallbackInfo info) {
        if (Minecraft.getInstance().hasSingleplayerServer()) info.cancel();
    }
}
