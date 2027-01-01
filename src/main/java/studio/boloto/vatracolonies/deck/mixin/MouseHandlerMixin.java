package studio.boloto.vatracolonies.deck.mixin;

import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import studio.boloto.vatracolonies.deck.InputGate;
import studio.boloto.vatracolonies.deck.VirtualMouse;

/** onMove, onPress and onScroll: sorts out a finger, a real mouse and what Steam makes of the Deck's buttons. */
@Mixin(value = MouseHandler.class, remap = false)
public abstract class MouseHandlerMixin implements VirtualMouse.Handler {
    @Invoker(value = "m_91561_", remap = false)
    @Override
    public abstract void vatra$move(long window, double x, double y);

    @Invoker(value = "m_91530_", remap = false)
    @Override
    public abstract void vatra$press(long window, int button, int action, int modifiers);

    @Invoker(value = "m_91526_", remap = false)
    @Override
    public abstract void vatra$scroll(long window, double x, double y);

    @Inject(method = "m_91561_", at = @At("HEAD"), cancellable = true, remap = false)
    private void vatra$moved(long window, double x, double y, CallbackInfo info) {
        if (InputGate.moved(x, y)) info.cancel();
    }

    @Inject(method = "m_91530_", at = @At("HEAD"), cancellable = true, remap = false)
    private void vatra$pressed(long window, int button, int action, int modifiers, CallbackInfo info) {
        if (InputGate.clicked(button, action)) info.cancel();
    }

    @Inject(method = "m_91526_", at = @At("HEAD"), cancellable = true, remap = false)
    private void vatra$scrolled(long window, double x, double y, CallbackInfo info) {
        if (InputGate.scrolled()) info.cancel();
    }
}
