package studio.boloto.vatracolonies.mixin.client;

import java.io.InputStream;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.AbstractPackResources;
import net.minecraft.server.packs.FilePackResources;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.IoSupplier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import studio.boloto.vatracolonies.client.FightersKeepLooks;

/** Leaves the creatures Epic Fight animates out of Fresh Animations. See FightersKeepLooks. */
@Mixin(FilePackResources.class)
public abstract class FilePackResourcesMixin extends AbstractPackResources {
    protected FilePackResourcesMixin(String name, boolean builtIn) {
        super(name, builtIn);
    }

    @Inject(method = "m_214146_", remap = false, at = @At("HEAD"), cancellable = true)
    private void vatra$hideFighters(PackType type, ResourceLocation at, CallbackInfoReturnable<IoSupplier<InputStream>> cir) {
        if (type == PackType.CLIENT_RESOURCES && FightersKeepLooks.hides(packId(), at.getNamespace(), at.getPath())) cir.setReturnValue(null);
    }

    @ModifyVariable(method = "m_8031_", remap = false, at = @At("HEAD"), argsOnly = true)
    private PackResources.ResourceOutput vatra$listWithoutFighters(PackResources.ResourceOutput out) {
        String pack = packId();
        if (!pack.contains("FreshAnimations")) return out;
        return (at, file) -> {
            if (!FightersKeepLooks.hides(pack, at.getNamespace(), at.getPath())) out.accept(at, file);
        };
    }
}
