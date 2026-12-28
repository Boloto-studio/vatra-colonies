package studio.boloto.vatracolonies.mixin;

import net.minecraft.core.RegistryAccess;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import studio.boloto.vatracolonies.world.PlainShapes;

/** The architect's cutter gives the ordinary slab, stairs, wall or fence where there is one. */
@Pseudo
@Mixin(targets = "com.ldtteam.domumornamentum.recipe.architectscutter.ArchitectsCutterRecipe", remap = false)
public abstract class ArchitectsCutterRecipeMixin {
    @Inject(method = "m_5874_", at = @At("RETURN"), cancellable = true, remap = false, require = 0)
    private void vatra$ordinaryBlock(Container inputs, RegistryAccess registries, CallbackInfoReturnable<ItemStack> result) {
        ItemStack plain = PlainShapes.item(result.getReturnValue());
        if (plain != null) result.setReturnValue(plain);
    }
}
