package studio.boloto.vatracolonies.deck.mixin;

import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import studio.boloto.vatracolonies.deck.DeckGlyphs;
import studio.boloto.vatracolonies.deck.VirtualKeys;

/** getTranslatedKeyMessage: every place that names a key shows the Deck's button instead while the Deck is being used. */
@Mixin(value = KeyMapping.class, remap = false)
public class KeyMappingMixin implements VirtualKeys.Clicked {
    @Shadow(remap = false)
    private int f_90818_; // clickCount

    @Inject(method = "m_90863_", at = @At("HEAD"), cancellable = true, remap = false)
    private void vatra$button(CallbackInfoReturnable<Component> info) {
        Component button = DeckGlyphs.of((KeyMapping) (Object) this);
        if (button != null) info.setReturnValue(button);
    }

    @Override
    public void vatra$click() {
        f_90818_++;
    }
}
