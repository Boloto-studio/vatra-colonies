package studio.boloto.vatracolonies.mixin.corpse;

import de.maxhenkel.corpse.gui.CorpseAdditionalContainer;
import de.maxhenkel.corpse.gui.CorpseContainerBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import studio.boloto.vatracolonies.body.Accessories;

/** The same on the page for what didn't fit. Its slots count on the list's length, so empty places stay. */
@Mixin(value = CorpseAdditionalContainer.class, remap = false)
public abstract class CorpseAdditionalMixin extends CorpseContainerBase {
    private CorpseAdditionalMixin() {
        super(null, 0, null, null, false, false);
    }

    @Inject(method = "transferItems", at = @At("HEAD"), remap = false)
    private void vatra$wear(CallbackInfo info) {
        if (isEditable()) Accessories.putOn(playerInventory.player, corpse.getDeath().getAdditionalItems());
    }
}
