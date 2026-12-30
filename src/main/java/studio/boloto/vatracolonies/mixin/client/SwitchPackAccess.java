package studio.boloto.vatracolonies.mixin.client;

import com.ldtteam.blockui.views.BOWindow;
import com.ldtteam.structurize.client.gui.WindowSwitchPack;
import com.ldtteam.structurize.storage.StructurePackMeta;
import java.util.function.Predicate;
import java.util.function.Supplier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Where the style list goes back to, and which styles fit there. */
@Mixin(value = WindowSwitchPack.class, remap = false)
public interface SwitchPackAccess {
    @Accessor("prevWindow")
    Supplier<BOWindow> vatra$back();

    @Accessor("packPredicate")
    Predicate<StructurePackMeta> vatra$fits();
}
