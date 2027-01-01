package studio.boloto.vatracolonies.deck.mixin;

import net.minecraft.client.KeyboardHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import studio.boloto.vatracolonies.deck.InputGate;
import studio.boloto.vatracolonies.deck.VirtualKeys;

/** keyPress and charTyped: leaves out the keys Steam presses for the Deck's buttons, which the mod reads itself. */
@Mixin(value = KeyboardHandler.class, remap = false)
public abstract class KeyboardHandlerMixin implements VirtualKeys.Typist {
    @Invoker(value = "m_90889_", remap = false)
    @Override
    public abstract void vatra$type(long window, int letter, int modifiers);

    @Inject(method = "m_90893_", at = @At("HEAD"), cancellable = true, remap = false)
    private void vatra$key(long window, int key, int scan, int action, int modifiers, CallbackInfo info) {
        if (InputGate.key(key, action)) info.cancel();
    }

    @Inject(method = "m_90889_", at = @At("HEAD"), cancellable = true, remap = false)
    private void vatra$typed(long window, int letter, int modifiers, CallbackInfo info) {
        if (InputGate.typed()) info.cancel();
    }
}
