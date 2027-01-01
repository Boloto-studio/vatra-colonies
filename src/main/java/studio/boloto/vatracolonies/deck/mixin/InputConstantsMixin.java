package studio.boloto.vatracolonies.deck.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import studio.boloto.vatracolonies.deck.VirtualKeys;

/** isKeyDown(window, key): keys the Deck's buttons hold down count too. */
@Mixin(value = InputConstants.class, remap = false)
public class InputConstantsMixin {
    @Inject(method = "m_84830_", at = @At("HEAD"), cancellable = true, remap = false)
    private static void vatra$deckKey(long window, int key, CallbackInfoReturnable<Boolean> info) {
        Boolean down = VirtualKeys.down(key);
        if (down != null) info.setReturnValue(down);
    }
}
