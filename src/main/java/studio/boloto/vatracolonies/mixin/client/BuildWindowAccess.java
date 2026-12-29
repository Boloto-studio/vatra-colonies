package studio.boloto.vatracolonies.mixin.client;

import com.ldtteam.structurize.client.gui.AbstractBlueprintManipulationWindow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Puts the preview at the right height for its plan. */
@Mixin(value = AbstractBlueprintManipulationWindow.class, remap = false)
public interface BuildWindowAccess {
    @Invoker("adjustToGroundOffset")
    void vatra$toGround();
}
