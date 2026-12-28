package studio.boloto.vatracolonies.menus;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * A wooden board with words. Under the mouse it lifts, its letters hop one after another, a glint crosses the wood once, and the two
 * carved marks light up and go on glowing.
 */
class TextButton extends Wood {
    private static final ResourceLocation PLAIN = Art.of("button"), HOVER = Art.of("button_hover"), RED = Art.of("button_red"), RED_HOVER = Art.of("button_red_hover"), OFF = Art.of("button_off");
    private static final int EDGE = 0xFF3A2A20;
    private static final float HOP = 260, APART = 20, GLINT = 420, MARKS = 300, GLOW = 1300;

    private boolean red;

    TextButton(int x, int y, int width, Component text, Runnable action) {
        super(x, y, width, 20, text, action);
    }

    /** For the one button of a menu that ends something. */
    TextButton red(boolean red) {
        this.red = red;
        return this;
    }

    @Override
    TextButton tip(Component tip) {
        super.tip(tip);
        return this;
    }

    /** The board alone, also used for signs that aren't buttons. */
    static void board(GuiGraphics g, int x, int y, int width) {
        Art.slices(g, PLAIN, x, y, width, 20, 20, 0, 200, 20);
    }

    @Override
    protected void draw(GuiGraphics g, int mouseX, int mouseY) {
        boolean lit = lit(), still = Motion.still();
        Art.slices(g, !active ? OFF : red ? lit ? RED_HOVER : RED : lit ? HOVER : PLAIN, 0, 0, width, 20, 20, 0, 200, 20);
        if (lit && !still) Art.glint(g, 6, 2, width - 12, 16, 60, 0x55FFF3D4, 0x22FFF3D4, (float) Math.floor(glowing() / GLINT * 14) / 14);
        letters(g, lit && !still, !active ? 0xFFB5B0AC : lit ? 0xFFFFFFA0 : 0xFFFFFFFF);
        if (lit) marks(g, still);
    }

    private void letters(GuiGraphics g, boolean hop, int color) {
        Font font = Minecraft.getInstance().font;
        String text = getMessage().getString();
        float full = font.getSplitter().stringWidth(text), room = width - 38, small = Math.min(1, room / Math.max(1, full));
        int count = text.codePointCount(0, text.length());
        g.pose().pushPose();
        g.pose().translate(Art.snap((width - full * small) / 2), 6 + (1 - small) * 4, 0);
        g.pose().scale(small, small, 1);
        // scripts whose letters join can't be taken apart
        if (!hop || glowing() >= HOP + APART * count || font.isBidirectional()) {
            Art.text(g, text, 0, 0, color, EDGE);
        } else {
            float x = 0;
            for (int at = 0, k = 0; at < text.length(); k++) {
                String letter = text.substring(at, at += Character.charCount(text.codePointAt(at)));
                Art.text(g, letter, x, hop(glowing() - k * APART), color, EDGE);
                x += font.getSplitter().stringWidth(letter);
            }
        }
        g.pose().popPose();
    }

    /** Up three pixels in a little less than half the time, then down again, each in four steps. */
    private static float hop(float age) {
        float t = age / HOP;
        if (t <= 0 || t >= 1) return 0;
        return Art.snap(-3 * (t < .45f ? (float) Math.floor(t / .45f * 4) / 4 : 1 - (float) Math.floor((t - .45f) / .55f * 4) / 4));
    }

    private void marks(GuiGraphics g, boolean still) {
        float age = glowing(), size = 1, light = 1;
        if (!still && age < MARKS) {
            light = (float) Math.floor(age / MARKS * 3) / 3;
            size = 2.2f - 1.2f * light;
        } else if (!still) {
            float turn = (age - MARKS) / GLOW % 2;
            light = 1 - .45f * (float) Math.floor((turn < 1 ? turn : 2 - turn) * 4) / 4;
        }
        if (light <= 0) return;
        for (float middle : new float[]{13.5f, width - 13.5f}) {
            g.pose().pushPose();
            g.pose().translate(middle, 9.5f, 0);
            g.pose().scale(size, size, 1);
            g.pose().translate(-3.5f, -3.5f, 0);
            RenderSystem.setShaderColor(1, 1, 1, light);
            Art.picture(g, Art.MARK, 0, 0, 7, 7);
            RenderSystem.setShaderColor(1, 1, 1, 1);
            g.pose().popPose();
        }
    }
}
