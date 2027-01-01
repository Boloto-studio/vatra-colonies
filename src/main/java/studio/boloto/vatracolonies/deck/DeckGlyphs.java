package studio.boloto.vatracolonies.deck;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.controls.KeyBindsScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import studio.boloto.vatracolonies.VatraColonies;

/** The pictures of the Deck's buttons, in text and next to it. */
public final class DeckGlyphs {
    public static final String SWAP = "vatracolonies.deck.swap.";
    private static final ResourceLocation BUTTONS = new ResourceLocation(VatraColonies.MOD_ID, "textures/gui/deck/buttons.png");

    private DeckGlyphs() {}

    /** Whether buttons are shown in place of keys: on a Deck, until a mouse or keyboard is used. */
    public static boolean on() {
        return DeckHere.YES && Deck.running() && !Deck.keyboard();
    }

    /** The button that does what this key does, or null to show the key. */
    @Nullable
    public static Component of(KeyMapping key) {
        // the list where keyboard keys are changed has to show those
        if (!on() || Minecraft.getInstance().screen instanceof KeyBindsScreen) return null;
        PadButton button = BuildPad.button(key.getName());
        if (button == null) button = Bindings.button(key.getName());
        return button == null ? null : Component.literal(button.glyph());
    }

    /** How wide the coloured picture is. */
    public static int width(PadButton button) {
        return switch (button) {
            case L1, R1, L2, R2, L4, L5, R4, R5 -> 17;
            default -> 13;
        };
    }

    /** The coloured picture, 13 high. */
    public static void draw(GuiGraphics g, PadButton button, int x, int y) {
        com.mojang.blaze3d.systems.RenderSystem.enableBlend();
        g.blit(BUTTONS, x, y, button.ordinal() % 13 * 19, button.ordinal() / 13 * 13, width(button), 13, 247, 26);
    }

    /**
     * Draws the picture for a key instead of its name.
     *
     * @return how wide it is, or 0 when the key's name should be shown
     */
    public static int draw(GuiGraphics g, KeyMapping key, int x, int y, boolean onlyMeasure) {
        if (!on()) return 0;
        PadButton button = Bindings.button(key.getName());
        if (button == null) return 0;
        if (!onlyMeasure) draw(g, button, x, y);
        return width(button);
    }
}
