package studio.boloto.vatracolonies.mixin.client;

import com.ldtteam.structurize.client.gui.WindowSwitchPack;
import com.ldtteam.structurize.storage.StructurePackMeta;
import net.minecraft.client.resources.language.I18n;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Lets a resource pack replace a building style's description, with the text "vatra.style_note.[style name]". */
@Mixin(value = WindowSwitchPack.class, remap = false)
public abstract class WindowSwitchPackMixin {
    @Redirect(method = "fillForMeta", at = @At(value = "INVOKE",
            target = "Lcom/ldtteam/structurize/storage/StructurePackMeta;getDesc()Ljava/lang/String;"))
    private static String vatra$styleNote(StructurePackMeta pack) {
        String key = "vatra.style_note." + pack.getName();
        return I18n.exists(key) ? I18n.get(key) : pack.getDesc();
    }
}
