package studio.boloto.vatracolonies.mixin.client;

import com.minecolonies.core.client.gui.WindowHireWorker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import studio.boloto.vatracolonies.menus.MenusConfig;

/** Puts the buttons for the jobs of a building below our sheet's title. */
@Mixin(value = WindowHireWorker.class, remap = false)
public abstract class WindowHireWorkerMixin {
    @ModifyConstant(method = "setupJobButtons", constant = @Constant(intValue = 15))
    private int vatra$left(int x) {
        return MenusConfig.cityBook() ? 22 : x;
    }

    @ModifyConstant(method = "setupJobButtons", constant = @Constant(intValue = 30))
    private int vatra$below(int y) {
        return MenusConfig.cityBook() ? 44 : y;
    }
}
