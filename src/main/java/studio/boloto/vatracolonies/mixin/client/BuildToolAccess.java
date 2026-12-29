package studio.boloto.vatracolonies.mixin.client;

import com.ldtteam.structurize.blueprints.v1.Blueprint;
import com.ldtteam.structurize.client.gui.WindowExtendedBuildTool;
import java.util.function.BiConsumer;
import java.util.function.Predicate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Who opened the window, and what may be built. */
@Mixin(value = WindowExtendedBuildTool.class, remap = false)
public interface BuildToolAccess {
    @Accessor("selectionCallback")
    BiConsumer<?, ?> vatra$chooser();

    @Accessor("availableBlueprintPredicate")
    Predicate<Blueprint> vatra$allowed();
}
