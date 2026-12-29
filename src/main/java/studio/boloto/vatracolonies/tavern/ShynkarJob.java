package studio.boloto.vatracolonies.tavern;

import com.minecolonies.api.client.render.modeltype.ModModelTypes;
import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.core.colony.jobs.AbstractJob;
import net.minecraft.resources.ResourceLocation;

public class ShynkarJob extends AbstractJob<ShynkarAI, ShynkarJob> {
    public ShynkarJob(ICitizenData citizen) {
        super(citizen);
    }

    @Override
    public ResourceLocation getModel() {
        return ModModelTypes.COOK_ID;
    }

    @Override
    public ShynkarAI generateAI() {
        return new ShynkarAI(this);
    }
}
