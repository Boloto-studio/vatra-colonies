package studio.boloto.vatracolonies.mixin.client;

import com.ldtteam.blockui.Loader;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import studio.boloto.vatracolonies.citybook.CityLayouts;

/** Reads the city book's layout in place of MineColonies' own, where there is one. */
@Mixin(value = Loader.class, remap = false)
public abstract class LoaderMixin {
    @ModifyVariable(method = "createFromXMLFile(Lnet/minecraft/resources/ResourceLocation;Lcom/ldtteam/blockui/views/View;)V", at = @At("HEAD"), argsOnly = true)
    private static ResourceLocation vatra$ours(ResourceLocation layout) {
        return CityLayouts.swap(layout);
    }
}
