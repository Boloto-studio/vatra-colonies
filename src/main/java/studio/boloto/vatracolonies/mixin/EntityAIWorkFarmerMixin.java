package studio.boloto.vatracolonies.mixin;

import com.minecolonies.api.colony.buildingextensions.IBuildingExtension;
import com.minecolonies.api.entity.ai.statemachine.states.IAIState;
import com.minecolonies.core.colony.buildingextensions.FarmField;
import com.minecolonies.core.colony.buildings.modules.BuildingExtensionsModule;
import com.minecolonies.core.colony.buildings.workerbuildings.BuildingFarmer;
import com.minecolonies.core.colony.jobs.JobFarmer;
import com.minecolonies.core.entity.ai.workers.crafting.AbstractEntityAICrafting;
import com.minecolonies.core.entity.ai.workers.production.agriculture.EntityAIWorkFarmer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.StemBlock;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import studio.boloto.vatracolonies.SeasonPlan;
import studio.boloto.vatracolonies.SeasonalFarming;

/**
 * Switches the farmer's fields to the season's crop, and lets the harvest round pull plants that are in its way.
 * The high priority puts this after MineColonies Tweaks and Compatibility, which change the same methods.
 */
@Mixin(value = EntityAIWorkFarmer.class, remap = false, priority = 1500)
public abstract class EntityAIWorkFarmerMixin extends AbstractEntityAICrafting<JobFarmer, BuildingFarmer> {
    private EntityAIWorkFarmerMixin(@NotNull JobFarmer job) {
        super(job);
    }

    @Shadow
    private BlockPos getSurfacePos(BlockPos position) {
        throw new AssertionError();
    }

    @Shadow
    private boolean tryToPlant(FarmField field, BlockPos position) {
        throw new AssertionError();
    }

    @Inject(method = "prepareForFarming", at = @At("HEAD"))
    private void vatra$followSeason(CallbackInfoReturnable<IAIState> cir) {
        if (building == null) return;
        for (IBuildingExtension field : building.getFirstModuleOccurance(BuildingExtensionsModule.class).getOwnedExtensions()) {
            if (field instanceof FarmField farmField) SeasonalFarming.followSeason(farmField, building);
        }
    }

    @Inject(method = "findHarvestableSurface", at = @At("HEAD"), cancellable = true)
    private void vatra$findPlantToRemove(BlockPos position, CallbackInfoReturnable<BlockPos> cir) {
        BlockPos surface = vatra$surfaceToClear(position);
        if (surface != null) cir.setReturnValue(surface);
    }

    @Inject(method = "harvestIfAble", at = @At("HEAD"), cancellable = true)
    private void vatra$removePlant(BlockPos position, CallbackInfoReturnable<Boolean> cir) {
        BlockPos surface = vatra$surfaceToClear(position);
        if (surface == null) return;
        // mineBlock takes a few ticks and returns false until the plant is gone.
        if (!mineBlock(surface.above())) {
            cir.setReturnValue(false);
            return;
        }
        FarmField field = vatra$currentField();
        boolean stem = field.getSeed().getItem() instanceof BlockItem item && item.getBlock() instanceof StemBlock;
        if (!stem) tryToPlant(field, position);
        cir.setReturnValue(true);
    }

    @Unique
    private FarmField vatra$currentField() {
        return building.getFirstModuleOccurance(BuildingExtensionsModule.class).getCurrentExtension() instanceof FarmField field ? field : null;
    }

    /** The ground under a plant that has to go, or null if this spot is fine. */
    @Unique
    private BlockPos vatra$surfaceToClear(BlockPos position) {
        FarmField field = vatra$currentField();
        SeasonPlan plan = field == null ? null : SeasonalFarming.activePlan(field, building.getBuildingLevel());
        if (plan == null) return null;
        BlockPos surface = getSurfacePos(position);
        return surface != null && SeasonalFarming.shouldRemove(plan, field.getSeed(), world, surface.above()) ? surface : null;
    }
}
