package studio.boloto.vatracolonies.mixin.client;

import com.minecolonies.api.colony.IColonyView;
import com.minecolonies.api.colony.buildings.views.IBuildingView;
import com.minecolonies.api.tileentities.AbstractTileEntityScarecrow;
import com.minecolonies.core.client.gui.AbstractWindowSkeleton;
import com.minecolonies.core.client.gui.containers.WindowField;
import com.minecolonies.core.colony.buildingextensions.FarmField;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import sereneseasons.api.season.Season;
import studio.boloto.vatracolonies.client.SeasonSlots;

/** Swaps the field menu's single seed button for four season slots once the farm is high enough level. */
@Mixin(value = WindowField.class, remap = false, priority = 1500)
public abstract class WindowFieldMixin extends AbstractWindowSkeleton {
    @Shadow
    private FarmField farmField;
    @Shadow
    @Final
    private AbstractTileEntityScarecrow tileEntityScarecrow;

    @Unique
    private SeasonSlots vatra$slots;
    /** The season being picked for while the seed list is open, or null for MineColonies' own button. */
    @Unique
    private Season vatra$picking;

    private WindowFieldMixin(String resource) {
        super(resource);
    }

    @Shadow
    private void selectSeed() {}

    @Shadow
    private IColonyView getCurrentColony() {
        throw new AssertionError();
    }

    @Inject(method = "<init>", at = @At("TAIL"))
    private void vatra$addSlots(AbstractTileEntityScarecrow scarecrow, CallbackInfo ci) {
        vatra$slots = new SeasonSlots(this, season -> {
            vatra$picking = season;
            selectSeed();
        });
        vatra$update();
    }

    @Inject(method = "onUpdate", at = @At("TAIL"))
    private void vatra$onUpdate(CallbackInfo ci) {
        vatra$update();
    }

    @Inject(method = "setSeed", at = @At("HEAD"), cancellable = true)
    private void vatra$setSeasonSeed(ItemStack stack, CallbackInfo ci) {
        if (vatra$picking == null) return;
        vatra$slots.setSeed(vatra$picking, stack);
        vatra$picking = null;
        ci.cancel();
    }

    @Unique
    private void vatra$update() {
        IColonyView colony = getCurrentColony();
        IBuildingView farm = colony != null && farmField != null && farmField.isTaken() ? colony.getBuilding(farmField.getBuildingId()) : null;
        vatra$slots.update(colony, farmField, farm == null ? 0 : farm.getBuildingLevel(), tileEntityScarecrow.getBlockPos());
    }
}
