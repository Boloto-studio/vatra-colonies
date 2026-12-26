package studio.boloto.vatracolonies.mixin;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import studio.boloto.vatracolonies.skills.MaisterEvents;

/** Charcoal Burner: charcoal burns longer. */
@Mixin(value = AbstractFurnaceBlockEntity.class, remap = false)
public class AbstractFurnaceBlockEntityMixin {
    @Inject(method = "m_7743_", at = @At("RETURN"), cancellable = true, remap = false)
    private void vatra$charcoal(ItemStack fuel, CallbackInfoReturnable<Integer> info) {
        info.setReturnValue(MaisterEvents.burnTime((AbstractFurnaceBlockEntity) (Object) this, fuel, info.getReturnValue()));
    }
}
