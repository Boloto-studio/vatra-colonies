package studio.boloto.vatracolonies.mixin.client;

import com.mojang.serialization.Lifecycle;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.core.LayeredRegistryAccess;
import net.minecraft.server.RegistryLayer;
import net.minecraft.world.level.storage.PrimaryLevelData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import studio.boloto.vatracolonies.menu.DepartureScreen;

/** The character on the menu also walks off before a new world is made. */
@Mixin(CreateWorldScreen.class)
public abstract class CreateWorldScreenMixin {
    // createNewWorld
    @Shadow(remap = false)
    private void m_245184_(PrimaryLevelData.SpecialWorldProperty kind, LayeredRegistryAccess<RegistryLayer> registries, Lifecycle lifecycle) {}

    @Inject(method = "m_245184_", at = @At("HEAD"), cancellable = true, remap = false)
    private void vatra$walkOff(PrimaryLevelData.SpecialWorldProperty kind, LayeredRegistryAccess<RegistryLayer> registries, Lifecycle lifecycle, CallbackInfo ci) {
        if (DepartureScreen.holdUp(() -> m_245184_(kind, registries, lifecycle))) ci.cancel();
    }
}
