package studio.boloto.vatracolonies.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import sereneseasons.season.SeasonalCropGrowthHandler;
import studio.boloto.vatracolonies.SeasonalFarming;

/** Crops grow out of season below sloped glass from the Architect's Cutter too. */
@Mixin(value = SeasonalCropGrowthHandler.class, remap = false)
public abstract class GreenhouseGlassMixin {
    @Inject(method = "isGlassAboveBlock", at = @At("RETURN"), cancellable = true)
    private static void vatra$slopedGlass(Level level, BlockPos crop, CallbackInfoReturnable<Boolean> result) {
        if (!result.getReturnValue() && SeasonalFarming.slopedGlassAbove(level, crop)) result.setReturnValue(true);
    }
}
