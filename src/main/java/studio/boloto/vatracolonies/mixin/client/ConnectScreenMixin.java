package studio.boloto.vatracolonies.mixin.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import studio.boloto.vatracolonies.menu.DepartureScreen;

/** The character on the menu walks off before the game connects to a server. */
@Mixin(ConnectScreen.class)
public class ConnectScreenMixin {
    // startConnecting
    @Inject(method = "m_278792_", at = @At("HEAD"), cancellable = true, remap = false)
    private static void vatra$walkOff(Screen parent, Minecraft mc, ServerAddress address, ServerData server, boolean quickPlay, CallbackInfo ci) {
        if (DepartureScreen.holdUp(() -> ConnectScreen.startConnecting(parent, mc, address, server, quickPlay))) ci.cancel();
    }
}
