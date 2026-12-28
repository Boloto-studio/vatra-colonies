package studio.boloto.vatracolonies.menus;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

/** A line on paper to write on. */
final class PaperBox extends EditBox {
    private final Component hint;

    PaperBox(int x, int y, int w, Component hint, String text) {
        super(Minecraft.getInstance().font, x + 5, y + 5, w - 10, 12, hint);
        this.hint = hint;
        setBordered(false);
        setMaxLength(32);
        setValue(text);
    }

    @Override
    public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(getX() - 5, getY() - 5, getX() + width + 5, getY() + 12, 0xFF936946);
        g.fill(getX() - 4, getY() - 4, getX() + width + 4, getY() + 11, 0xFFFFF0D8);
        String text = getValue();
        Art.text(g, text.isEmpty() && !isFocused() ? hint.getString() : text, getX(), getY(), text.isEmpty() ? Book.SOFT : Book.INK, 0);
        int caret = getX() + Minecraft.getInstance().font.width(text.substring(0, Math.min(text.length(), getCursorPosition())));
        if (isFocused() && Motion.now() / 500 % 2 == 0) g.fill(caret, getY() - 1, caret + 1, getY() + 9, Book.INK);
    }
}
