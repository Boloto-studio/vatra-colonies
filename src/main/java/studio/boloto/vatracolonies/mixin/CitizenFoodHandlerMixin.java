package studio.boloto.vatracolonies.mixin;

import com.google.common.collect.EvictingQueue;
import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.entity.citizen.citizenhandlers.ICitizenFoodHandler;
import com.minecolonies.core.entity.citizen.citizenhandlers.CitizenFoodHandler;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.world.item.Item;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import studio.boloto.vatracolonies.citizens.Meals;

/** How good the last ten meals were: cooked meals of any mod count, and before house level 3 everything was good enough. MineColonies itself fills in variety and quality the wrong way round. */
@Mixin(value = CitizenFoodHandler.class, remap = false)
public abstract class CitizenFoodHandlerMixin {
    @Shadow @Final private ICitizenData citizenData;
    @Shadow @Final private EvictingQueue<Item> lastEatenFoods;

    @Inject(method = "getFoodHappinessStats", at = @At("RETURN"), cancellable = true)
    private void vatra$count(CallbackInfoReturnable<ICitizenFoodHandler.CitizenFoodStats> result) {
        int home = citizenData.getHomeBuilding() == null ? 0 : citizenData.getHomeBuilding().getBuildingLevel(), good = 0;
        Set<Item> kinds = new HashSet<>();
        for (Item each : lastEatenFoods) {
            if (Meals.proper(each)) good++;
            kinds.add(each);
        }
        int variety = Math.max(1, kinds.size());
        if (home < Meals.PICKY_FROM) {
            good = Math.max(good, 1);
            variety = Math.max(variety, home + 1);
        }
        result.setReturnValue(new ICitizenFoodHandler.CitizenFoodStats(variety, good));
    }
}
