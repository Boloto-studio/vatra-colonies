package studio.boloto.vatracolonies.menus;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** The big board with a picture and two lines. It lifts and glints, but its letters stay where they are. */
final class SignButton extends Wood {
    static final int WIDTH = 164, HEIGHT = 36;
    private static final ResourceLocation PLAIN = Art.of("sign"), HOVER = Art.of("sign_hover");

    private final Component below;
    private final ResourceLocation picture;

    SignButton(int x, int y, Component text, Component below, ResourceLocation picture, Runnable action) {
        super(x, y, WIDTH, HEIGHT, text, action);
        this.below = below;
        this.picture = picture;
    }

    @Override
    protected void draw(GuiGraphics g, int mouseX, int mouseY) {
        Art.picture(g, lit() ? HOVER : PLAIN, 0, 0, WIDTH, HEIGHT);
        if (lit() && !Motion.still()) Art.glint(g, 3, 2, WIDTH - 6, HEIGHT - 7, 70, 0x40FFF3D4, 0x1CFFF3D4, (float) Math.floor(glowing() / 500 * 16) / 16);
        Art.fitted(g, picture, 5, 5, 25, 25);
        Art.text(g, getMessage().getString(), 39, 7, Art.PALE_GOLD, 0xFF2A1408);
        Art.text(g, Art.shorten(below.getString(), WIDTH - 39 - 8), 39, 18, Art.CREAM, 0xFF2A1408);
    }
}
