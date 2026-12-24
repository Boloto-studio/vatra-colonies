package studio.boloto.vatracolonies.mixin.client;

import com.minecolonies.api.colony.buildingextensions.IBuildingExtension;
import com.minecolonies.core.colony.buildings.workerbuildings.BuildingFarmer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import studio.boloto.vatracolonies.SeasonalField;

/** The farm hut menu's side of FarmerFieldsModuleMixin. */
@Mixin(value = BuildingFarmer.FarmerFieldsModuleView.class, remap = false)
public abstract class FarmerFieldsModuleViewMixin {
    @Inject(method = "canAssignFieldOverride", at = @At("RETURN"), cancellable = true)
    private void vatra$allowResting(IBuildingExtension extension, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ() && extension instanceof SeasonalField field
                && field.vatra$getPlan() != null && field.vatra$getPlan().hasAnySeed()) cir.setReturnValue(true);
    }
}
