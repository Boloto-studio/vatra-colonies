package studio.boloto.vatracolonies.guide;

import java.util.List;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.gui.handlers.IGuiContainerHandler;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CraftingScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.resources.ResourceLocation;
import studio.boloto.vatracolonies.VatraColonies;
import studio.boloto.vatracolonies.menus.MenusConfig;
import studio.boloto.vatracolonies.menus.OtherMods;

/** JEI finds this class by itself. It collects every mod's recipes, and the guide shows them; without JEI there is no guide. */
@JeiPlugin
public final class GuidePlugin implements IModPlugin {
    @Override
    public ResourceLocation getPluginUid() {
        return new ResourceLocation(VatraColonies.MOD_ID, "guide");
    }

    /** JEI starts again on joining a world and whenever recipes change. */
    @Override
    public void onRuntimeAvailable(IJeiRuntime runtime) {
        GuideIndex.start(runtime);
        // JEI forgets this switch when the game closes. Without the guide its list is the only one, so it stays.
        OtherMods.itemList(MenusConfig.itemWall() || !MenusConfig.guideOn());
    }

    @Override
    public void onRuntimeUnavailable() {
        GuideIndex.stop();
    }

    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        registration.addGuiContainerHandler(CraftingScreen.class, new Taken<>());
        registration.addGuiContainerHandler(InventoryScreen.class, new Taken<>());
    }

    /** Keeps JEI's own lists off the guide's pages. */
    private static final class Taken<T extends AbstractContainerScreen<?>> implements IGuiContainerHandler<T> {
        @Override
        public List<Rect2i> getGuiExtraAreas(T screen) {
            return Beside.areas(screen);
        }
    }
}
