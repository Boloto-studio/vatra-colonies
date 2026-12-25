package studio.boloto.vatracolonies.mixin;

import net.minecraft.server.MinecraftServer;
import net.minecraftforge.server.ServerLifecycleHooks;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Large Ore Deposits rereads its vein list whenever tags update. In single player that also happens on the player's
 * side while joining, when the world is already generating with the same list, and the world can freeze.
 * The list was loaded before the world started, so the second read isn't needed.
 */
@Pseudo
@Mixin(targets = "com.endertech.minecraft.mods.adlods.init.Features", remap = false)
public abstract class OreVeinReloadMixin {
    @Unique
    private static final Logger VATRA_LOG = LoggerFactory.getLogger("vatracolonies");

    @Inject(method = "reload", at = @At("HEAD"), cancellable = true)
    private void vatra$notWhileGenerating(CallbackInfo ci) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null || server.isSameThread()) return;
        VATRA_LOG.info("Kept the ore vein list: the world is already running");
        ci.cancel();
    }
}
