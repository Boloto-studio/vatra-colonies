package studio.boloto.vatracolonies.mixin.client;

import net.minecraft.client.CameraType;
import net.minecraft.client.Options;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import studio.boloto.vatracolonies.menus.AutoSize;
import studio.boloto.vatracolonies.camera.FreeCamera;

@Mixin(value = Options.class, remap = false)
public class OptionsMixin {
    /** Options.setCameraType: the view key. */
    @ModifyVariable(method = "m_92157_", at = @At("HEAD"), argsOnly = true, remap = false)
    private CameraType vatra$view(CameraType to) {
        return FreeCamera.change(((Options) (Object) this).getCameraType(), to);
    }

    /** The largest size the setting allows. Minecraft asks for size 0 there (the name is Forge 47.3.0's), which is our automatic one (AutoSizeMixin). */
    @ModifyArg(method = "lambda$new$90", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/platform/Window;m_85385_(IZ)I", remap = false), index = 0, remap = false)
    private static int vatra$largest(int size) {
        return AutoSize.LARGEST;
    }
}
