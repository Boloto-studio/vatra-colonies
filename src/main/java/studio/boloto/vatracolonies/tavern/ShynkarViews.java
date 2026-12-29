package studio.boloto.vatracolonies.tavern;

import com.ldtteam.blockui.views.BOWindow;
import com.minecolonies.api.crafting.ItemStorage;
import com.minecolonies.core.colony.buildings.moduleviews.ItemListModuleView;
import com.minecolonies.core.colony.buildings.moduleviews.SettingsModuleView;
import com.minecolonies.core.colony.buildings.moduleviews.WorkerBuildingModuleView;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import studio.boloto.vatracolonies.client.HireManagerWindow;

import java.util.LinkedHashSet;

/** The extra pages in the tavern menu. */
final class ShynkarViews {
    private ShynkarViews() {}

    static class Worker extends WorkerBuildingModuleView {
        @Override
        public boolean isPageVisible() {
            return getBuildingView().getBuildingLevel() > 0;
        }

        @Override
        public String getIcon() {
            return "workers";
        }

        @Override
        public String getDesc() {
            return "gui.vatracolonies.tavern.hire";
        }

        @Override
        @OnlyIn(Dist.CLIENT)
        public BOWindow getWindow() {
            return new HireManagerWindow(getBuildingView(), this);
        }
    }

    static class Settings extends SettingsModuleView {
        @Override
        public boolean isPageVisible() {
            return getBuildingView().getBuildingLevel() > 0;
        }

        @Override
        public String getIcon() {
            return "inventory";
        }

        @Override
        public String getDesc() {
            return "gui.vatracolonies.tavern.settings";
        }
    }

    static class BeerList extends ItemListModuleView {
        BeerList() {
            super(Shynkar.LIST_ID, "gui.vatracolonies.tavern.list", true, view -> {
                var items = new LinkedHashSet<ItemStorage>();
                Kegs.recipes(view.getColony().getWorld()).forEach(recipe -> items.add(new ItemStorage(Kegs.beer(recipe).copyWithCount(1))));
                return items;
            });
        }

        @Override
        public boolean isPageVisible() {
            return getBuildingView().getBuildingLevel() > 0;
        }

        @Override
        public String getIcon() {
            return "crafting";
        }
    }
}
