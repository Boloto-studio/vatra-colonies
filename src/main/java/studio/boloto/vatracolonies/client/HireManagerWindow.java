package studio.boloto.vatracolonies.client;

import com.ldtteam.blockui.controls.Button;
import com.minecolonies.api.colony.buildings.modules.IAssignmentModuleView;
import com.minecolonies.api.colony.buildings.views.IBuildingView;
import com.minecolonies.core.client.gui.WindowHireWorker;
import net.minecraft.network.chat.Component;

/** MineColonies' hire window, opened on the warehouse manager instead of the couriers. */
public class HireManagerWindow extends WindowHireWorker {
    public HireManagerWindow(IBuildingView warehouse, IAssignmentModuleView manager) {
        super(warehouse.getColony(), warehouse.getPosition());
        if (moduleViews.contains(manager)) {
            selectedModule = manager;
            findPaneOfTypeByID("mode", Button.class).setText(Component.translatable(manager.getHiringMode().getTranslationKey()));
        }
    }
}
