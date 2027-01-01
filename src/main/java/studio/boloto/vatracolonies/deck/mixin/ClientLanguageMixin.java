package studio.boloto.vatracolonies.deck.mixin;

import java.util.Map;
import net.minecraft.client.resources.language.ClientLanguage;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import studio.boloto.vatracolonies.deck.DeckGlyphs;

/** getOrDefault(key, otherwise): texts that name keys in words have a second version for the Deck, "vatracolonies.deck.swap." and their own name. */
@Mixin(value = ClientLanguage.class, remap = false)
public class ClientLanguageMixin {
    @Shadow(remap = false)
    @Final
    private Map<String, String> f_118910_; // storage

    @Inject(method = "m_118919_", at = @At("HEAD"), cancellable = true, remap = false)
    private void vatra$deckText(String key, String otherwise, CallbackInfoReturnable<String> info) {
        if (!DeckGlyphs.on()) return;
        String text = f_118910_.get(DeckGlyphs.SWAP + key);
        if (text != null) info.setReturnValue(text);
    }
}
