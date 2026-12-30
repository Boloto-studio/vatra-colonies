package studio.boloto.vatracolonies.mixin.corpse;

import de.maxhenkel.corpse.gui.CorpseContainerBase;
import de.maxhenkel.corpse.gui.CorpseInventoryContainer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import studio.boloto.vatracolonies.body.Accessories;

/** "Transfer items" on a body: accessories go on before anything else looks for a free slot. */
@Mixin(value = CorpseInventoryContainer.class, remap = false)
public abstract class CorpseInventoryMixin extends CorpseContainerBase {
    private CorpseInventoryMixin() {
        super(null, 0, null, null, false, false);
    }

    @Inject(method = "transferItems", at = @At("HEAD"), remap = false)
    private void vatra$wear(CallbackInfo info) {
        if (!isEditable()) return;
        var rest = corpse.getDeath().getAdditionalItems();
        Accessories.putOn(playerInventory.player, rest);
        rest.removeIf(ItemStack::isEmpty); // or the page for leftovers opens for nothing
    }
}
