package studio.boloto.vatracolonies.deck;

import io.redspace.ironsspellbooks.gui.overlays.SpellWheelOverlay;

/** Only used when Iron's Spells is there. Its wheel is picked from with the mouse. */
final class SpellWheel {
    private SpellWheel() {}

    static boolean open() {
        return SpellWheelOverlay.instance != null && SpellWheelOverlay.instance.active;
    }
}
