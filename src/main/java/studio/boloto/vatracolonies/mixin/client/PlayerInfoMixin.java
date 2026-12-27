package studio.boloto.vatracolonies.mixin.client;

import com.mojang.authlib.GameProfile;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import studio.boloto.vatracolonies.menu.CamperSkin;

/** After changing the skin from the main menu, the player sees it on themselves in worlds without restarting the game. */
@Mixin(PlayerInfo.class)
public class PlayerInfoMixin {
    @Shadow(remap = false)
    @Final
    private GameProfile f_105298_; // profile

    // getSkinLocation()
    @Inject(method = "m_105337_", at = @At("HEAD"), cancellable = true, remap = false)
    private void vatra$changedSkin(CallbackInfoReturnable<ResourceLocation> cir) {
        ResourceLocation skin = CamperSkin.changedTexture(f_105298_);
        if (skin != null) cir.setReturnValue(skin);
    }

    // getModelName()
    @Inject(method = "m_105336_", at = @At("HEAD"), cancellable = true, remap = false)
    private void vatra$changedArms(CallbackInfoReturnable<String> cir) {
        String model = CamperSkin.changedModel(f_105298_);
        if (model != null) cir.setReturnValue(model);
    }
}
