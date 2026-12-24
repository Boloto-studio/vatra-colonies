package studio.boloto.vatracolonies.mixin;

import com.minecolonies.api.colony.buildingextensions.IBuildingExtension;
import com.minecolonies.core.colony.buildings.workerbuildings.BuildingFarmer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import studio.boloto.vatracolonies.SeasonalField;

/** MineColonies only assigns fields that have a seed. A field resting this season counts too. */
@Mixin(value = BuildingFarmer.FarmerFieldsModule.class, remap = false)
public abstract class FarmerFieldsModuleMixin {
    @Inject(method = "canAssignExtensionOverride", at = @At("RETURN"), cancellable = true)
    private void vatra$allowResting(IBuildingExtension extension, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ() && extension instanceof SeasonalField field
                && field.vatra$getPlan() != null && field.vatra$getPlan().hasAnySeed()) cir.setReturnValue(true);
    }
}
