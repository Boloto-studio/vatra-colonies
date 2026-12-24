package studio.boloto.vatracolonies.warehouse;

import com.ldtteam.blockui.views.BOWindow;
import com.minecolonies.api.crafting.ItemStorage;
import com.minecolonies.core.colony.buildings.moduleviews.ItemListModuleView;
import com.minecolonies.core.colony.buildings.moduleviews.SettingsModuleView;
import com.minecolonies.core.colony.buildings.moduleviews.WorkerBuildingModuleView;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import studio.boloto.vatracolonies.client.HireManagerWindow;

import java.util.LinkedHashSet;

/** The extra pages in the warehouse menu. They appear once the job is unlocked. */
final class WarehouseViews {
    private WarehouseViews() {}

    static class Worker extends WorkerBuildingModuleView {
        @Override
        public boolean isPageVisible() {
            return getBuildingView().getBuildingLevel() >= WarehouseManager.UNLOCK_LEVEL;
        }

        @Override
        public String getIcon() {
            return "workers";
        }

        @Override
        public String getDesc() {
            return "gui.vatracolonies.warehouse.hire";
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
            return getBuildingView().getBuildingLevel() >= WarehouseManager.UNLOCK_LEVEL;
        }

        @Override
        public String getIcon() {
            return "inventory";
        }

        @Override
        public String getDesc() {
            return "gui.vatracolonies.warehouse.settings";
        }
    }

    static class PackingList extends ItemListModuleView {
        PackingList() {
            super(WarehouseManager.LIST_ID, "gui.vatracolonies.warehouse.list", true, view -> {
                var items = new LinkedHashSet<ItemStorage>();
                PackingRecipes.of(view.getColony().getWorld()).pack.keySet().forEach(item -> items.add(new ItemStorage(new ItemStack(item))));
                return items;
            });
        }

        @Override
        public boolean isPageVisible() {
            return getBuildingView().getBuildingLevel() >= WarehouseManager.UNLOCK_LEVEL;
        }

        @Override
        public String getIcon() {
            return "crafting";
        }
    }
}
