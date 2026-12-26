package studio.boloto.vatracolonies.mixin.create;

import com.simibubi.create.AllRecipeTypes;
import net.minecraft.world.item.crafting.Recipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import studio.boloto.vatracolonies.skills.MaisterEvents;

/** Crafters, mixers and presses can't make things that need a Maister. */
@Mixin(value = AllRecipeTypes.class, remap = false)
public class AllRecipeTypesMixin {
    @Inject(method = "shouldIgnoreInAutomation", at = @At("HEAD"), cancellable = true)
    private static void vatra$needsMaister(Recipe<?> recipe, CallbackInfoReturnable<Boolean> info) {
        if (MaisterEvents.lockedForMachines(recipe)) info.setReturnValue(true);
    }
}
