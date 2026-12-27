package studio.boloto.vatracolonies.report;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.network.chat.Component;

/** Minecraft's text box, in dark brown and without its letter counter until the text gets near the limit. */
final class TextBox extends MultiLineEditBox {
    private static final int LIMIT = 4000;
    static final int EDGE = 0xFF7A4B2C, EDGE_LIT = 0xFFE8C48C, INSIDE = 0xFF1D0E08;

    TextBox(Font font, int x, int y, int width, int height, Component hint, Component name) {
        super(font, x, y, width, height, hint, name);
        setCharacterLimit(LIMIT);
    }

    @Override
    protected void renderBackground(GuiGraphics g) {
        g.fill(getX(), getY(), getX() + width, getY() + height, isFocused() ? EDGE_LIT : EDGE);
        g.fill(getX() + 1, getY() + 1, getX() + width - 1, getY() + height - 1, INSIDE);
    }

    @Override
    protected void renderDecorations(GuiGraphics g) {
        if (getValue().length() > LIMIT * 9 / 10) super.renderDecorations(g);
    }
}
