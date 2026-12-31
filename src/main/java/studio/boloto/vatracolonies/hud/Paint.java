package studio.boloto.vatracolonies.hud;

import java.util.function.IntUnaryOperator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/** Pixel drawing for the HUD at interface scale. Colours are RGB, or ARGB where the name says so. */
final class Paint {
    /** Bronze, darkest to lightest: the same metal as the portrait frame. */
    static final int[] Z = {0x150B07, 0x23170D, 0x46311B, 0x6B4C29, 0x916C3B, 0xB99253, 0xE2C383};
    /** Filled bars, light to dark from top to bottom. */
    static final int[] HEALTH = {0xE58A74, 0xCC4A3C, 0xB4332C, 0x9C2626, 0x7C1A1F, 0x571218};
    static final int[] POISON = {0xD6D67E, 0xA9A83E, 0x8C8B2C, 0x716F22, 0x55531A, 0x3A3812};
    static final int[] WITHER = {0x8C7F86, 0x5E5258, 0x4A4046, 0x3A3237, 0x2B2529, 0x1D181B};
    static final int[] STAMINA = {0xCFE09A, 0x9CBF5C, 0x7DA545, 0x648A38, 0x4B6C2C, 0x334C20};
    static final int[] TIRED = {0xA4A290, 0x7C7A68, 0x66644F, 0x53513F, 0x403E30, 0x2D2B21};
    static final int[] MANA = {0xB4D6F2, 0x6FA4DC, 0x4C82C4, 0x3B69A8, 0x2C4F86, 0x1E365F};
    static final int[] FOOD = {0xF4CB94, 0xDB9A54, 0xC27E3A, 0xA4652C, 0x7F4B20, 0x573214};
    static final int[] GOLD = {0xFFF0C0, 0xF0C566, 0xD6A246, 0xB58232, 0x8C6124, 0x614218};
    static final int[] AIR = {0xE8FAFA, 0xA6DDE6, 0x78BCCC, 0x569CB0, 0x3E7C92, 0x2A5A6C};

    static final int TEXT = 0xF6E6CC, TITLE = 0xFFE2A0;
    private static final int GROOVE_TOP = 0x080403, GROOVE_DARK = 0x120A07, WELL = 0x1C110C;

    final GuiGraphics g;
    private int x0, y0;

    Paint(GuiGraphics g) {
        this.g = g;
    }

    Paint at(int x, int y) {
        x0 = x;
        y0 = y;
        return this;
    }

    void argb(int x, int y, int w, int h, int argb) {
        if (w > 0 && h > 0) g.fill(x0 + x, y0 + y, x0 + x + w, y0 + y + h, argb);
    }

    void rect(int x, int y, int w, int h, int rgb) {
        argb(x, y, w, h, 0xFF000000 | rgb);
    }

    /** One line of pixels from a up to, not including, b. */
    void row(int y, int a, int b, int rgb) {
        rect(a, y, b - a, 1, rgb);
    }

    void icon(HudIcons.Icon icon, int x, int y) {
        icon(icon, x, y, HudIcons.PLAIN);
    }

    void icon(HudIcons.Icon icon, int x, int y, int coat) {
        for (int i = 0; i < icon.runs.length; i += 4) rect(x + icon.runs[i], y + icon.runs[i + 1], icon.runs[i + 2], 1, HudIcons.colour(icon.runs[i + 3], coat));
    }

    private static int shade(int height, int line, int[] colours) {
        float f = (line + .5F) / height;
        return colours[line == 0 ? 0 : f < .24F ? 1 : f < .52F ? 2 : f < .72F ? 3 : f < .9F ? 4 : 5];
    }

    /** The empty groove of a bar. {@code end} says where each line stops, so that it leans like the whole piece. */
    void groove(int x, int y, int height, IntUnaryOperator end) {
        for (int j = 0; j < height; j++) row(y + j, x, end.applyAsInt(y + j), j == height - 1 ? 0x2A1B13 : j == 0 ? GROOVE_TOP : j < 3 ? GROOVE_DARK : WELL);
    }

    /** Fills a groove from {@code from} to {@code to}, counted from its left end. One colour, or six for a shaded bar with a bright tip. */
    void fill(int x, int y, int height, IntUnaryOperator end, float from, float to, int... colours) {
        for (int j = 0; j < height; j++) {
            int room = end.applyAsInt(y + j) - x;
            int a = from == 0 ? 0 : Math.max(0, Math.round(from) - j);
            int b = Math.min(Math.round(to) - j + (to >= room + j - 1 ? j : 0), room);
            if (b <= a) continue;
            row(y + j, x + a, x + b, colours.length == 1 ? colours[0] : shade(height, j, colours));
            if (colours.length > 1 && j < height - 1) argb(x + b - 1, y + j, 1, 1, 0x38FFFFFF);
        }
    }

    /** A light that runs along the filled part. */
    void sheen(int x, int y, int height, IntUnaryOperator end, float to, int at) {
        for (int j = 0; j < height; j++) {
            int a = Math.max(0, at - j), b = Math.min(Math.min(Math.round(to) - j, end.applyAsInt(y + j) - x), at - j + 7);
            argb(x + a, y + j, b - a, 1, 0x20FFFFFF);
        }
    }

    /** Colours a whole groove for a moment. */
    void glow(int x, int y, int height, IntUnaryOperator end, int rgb, float strength) {
        int argb = Math.round(255 * Math.min(1, strength)) << 24 | rgb;
        if (strength > .02F) for (int j = 0; j < height; j++) argb(x, y + j, end.applyAsInt(y + j) - x, 1, argb);
    }

    /** Text with a thin dark edge. */
    void text(String text, int x, int y, int rgb, float alpha) {
        int a = Math.round(255 * alpha);
        if (a < 5) return; // the font draws nearly invisible text as fully visible
        Font font = Minecraft.getInstance().font;
        int side = (a * 4 / 5) << 24 | 0x120805;
        g.drawString(font, text, x0 + x - 1, y0 + y, side, false);
        g.drawString(font, text, x0 + x + 1, y0 + y, side, false);
        g.drawString(font, text, x0 + x, y0 + y + 1, a << 24 | 0x120805, false);
        g.drawString(font, text, x0 + x, y0 + y, a << 24 | rgb, false);
    }

    static int width(String text) {
        return Minecraft.getInstance().font.width(text);
    }
}
