package studio.boloto.vatracolonies.warehouse;

import com.minecolonies.api.client.render.modeltype.ModModelTypes;
import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.core.colony.jobs.AbstractJob;
import net.minecraft.resources.ResourceLocation;

public class WarehouseManagerJob extends AbstractJob<WarehouseManagerAI, WarehouseManagerJob> {
    public WarehouseManagerJob(ICitizenData citizen) {
        super(citizen);
    }

    @Override
    public ResourceLocation getModel() {
        return ModModelTypes.COURIER_ID;
    }

    @Override
    public WarehouseManagerAI generateAI() {
        return new WarehouseManagerAI(this);
    }
}
