package studio.boloto.vatracolonies.menus;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Matrix4f;
import studio.boloto.vatracolonies.VatraColonies;

/** Pictures and drawing the wooden menus share. The pictures come from ui-kit/generated/menus_v1/mod_textures.py. */
public final class Art {
    public static final ResourceLocation WOOD = of("panel_wood"), PAPER = of("panel_paper"), SLIDER = of("slider"), DIVIDER = of("divider"), SLOT = of("slot"),
            TOOLTIP = of("tooltip"), MARK = of("mark"), LOGO = of("logo");
    public static final int INK = 0xFF45230F, GOLD = 0xFFF0C25A, PALE_GOLD = 0xFFFFE9A8, SAND = 0xFFE1B79D, CREAM = 0xFFFFDCC1, DARK = 0xFF280902, WAX = 0xFF7D0D19;
    /** The dark edge under light text. */
    public static final int SHADOW = 0xFF280902;

    private Art() {}

    public static ResourceLocation of(String name) {
        return new ResourceLocation(VatraColonies.MOD_ID, "textures/gui/menus/" + name + ".png");
    }

    public static ResourceLocation icon(String name) {
        return of("icon_" + name);
    }

    public static void see() {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
    }

    /** A whole picture at its own size. */
    public static void picture(GuiGraphics g, ResourceLocation texture, int x, int y, int w, int h) {
        see();
        g.blit(texture, x, y, 0, 0, w, h, w, h);
    }

    /** A whole picture at any size. */
    public static void fitted(GuiGraphics g, ResourceLocation texture, int x, int y, int w, int h) {
        see();
        g.blit(texture, x, y, w, h, 0, 0, 16, 16, 16, 16);
    }

    /** A picture at any size: corners stay as they are, edges and middle repeat. */
    public static void slices(GuiGraphics g, ResourceLocation texture, int x, int y, int w, int h, int borderX, int borderY, int textureW, int textureH) {
        see();
        int bx = Math.min(borderX, w / 2), by = Math.min(borderY, h / 2);
        for (int row = 0; row < h; ) {
            int[] tall = cut(row, h, by, textureH);
            for (int column = 0; column < w; ) {
                int[] wide = cut(column, w, bx, textureW);
                g.blit(texture, x + column, y + row, wide[0], tall[0], wide[1], tall[1], textureW, textureH);
                column += wide[1];
            }
            row += tall[1];
        }
    }

    /** The piece that starts at a spot along one side: where it is in the picture, and how long. */
    private static int[] cut(int at, int size, int border, int texture) {
        if (border > 0 && at < border) return new int[]{at, border - at};
        if (at >= size - border) return new int[]{texture - (size - at), size - at};
        return new int[]{border, Math.min(texture - 2 * border, size - border - at)};
    }

    public static void panel(GuiGraphics g, ResourceLocation texture, int x, int y, int w, int h) {
        slices(g, texture, x, y, w, h, 12, 12, 64, 64);
    }

    /** A line of text with its own dark edge; the game's would be grey. */
    public static void text(GuiGraphics g, FormattedCharSequence text, float x, float y, int color, int shadow) {
        Font font = Minecraft.getInstance().font;
        if (shadow != 0) g.drawString(font, dark(text), x + 1, y + 1, shadow, false);
        g.drawString(font, text, x, y, color, false);
    }

    public static void text(GuiGraphics g, String text, float x, float y, int color, int shadow) {
        Font font = Minecraft.getInstance().font;
        if (shadow != 0) g.drawString(font, text, x + 1, y + 1, shadow, false);
        g.drawString(font, text, x, y, color, false);
    }

    public static void centered(GuiGraphics g, String text, float middle, float y, int color, int shadow) {
        text(g, text, middle - Minecraft.getInstance().font.width(text) / 2f, y, color, shadow);
    }

    /** The same text without its own colours, for the edge under it. */
    private static FormattedCharSequence dark(FormattedCharSequence text) {
        return sink -> text.accept((at, style, letter) -> sink.accept(at, style.withColor((net.minecraft.network.chat.TextColor) null), letter));
    }

    /** Cuts text off with dots when there's no room for all of it. */
    public static String shorten(String text, int room) {
        Font font = Minecraft.getInstance().font;
        return font.width(text) <= room ? text : font.plainSubstrByWidth(text, Math.max(0, room - font.width("..."))) + "...";
    }

    public static void rope(GuiGraphics g, int x, int from, int to) {
        g.fill(x - 1, from, x + 4, to, DARK);
        for (int y = from; y < to; y++) g.fill(x, y, x + 3, y + 1, switch (Math.floorMod(to - y, 4)) {
            case 1 -> 0xFF6D4327;
            case 2 -> 0xFF845937;
            default -> 0xFFC19759;
        });
    }

    /** One colour turning into another from left to right. */
    public static void across(GuiGraphics g, float x0, float y0, float x1, float y1, int left, int right) {
        Matrix4f at = g.pose().last().pose();
        VertexConsumer out = g.bufferSource().getBuffer(RenderType.gui());
        corner(out, at, x0, y0, left);
        corner(out, at, x0, y1, left);
        corner(out, at, x1, y1, right);
        corner(out, at, x1, y0, right);
        g.flush();
    }

    private static void corner(VertexConsumer out, Matrix4f at, float x, float y, int argb) {
        out.vertex(at, x, y, 0).color(argb >> 16 & 255, argb >> 8 & 255, argb & 255, argb >>> 24).endVertex();
    }

    /** A dark soft-edged oval, the shadow on the ground. */
    public static void shadow(GuiGraphics g, int x, int y, int w, int h) {
        for (int row = 0; row < h; row++) {
            double up = (row + .5) / h * 2 - 1, half = Math.sqrt(1 - up * up);
            for (int layer = 0; layer < 4; layer++) {
                int side = (int) Math.round(half * w / 2 * (1 - layer * .13) - layer * 2);
                if (side > 0 && Math.abs(up) < 1 - layer * .12) g.fill(x + w / 2 - side, y + row, x + w / 2 + side, y + row + 1, 0x2A000000);
            }
        }
    }

    /**
     * A slanted light that crosses the wood once, clipped to the board.
     *
     * @param t how far it is, from 0 to 1
     */
    public static void glint(GuiGraphics g, int x, int y, int w, int h, int band, int bright, int soft, float t) {
        if (t < 0 || t >= 1) return;
        double length = band * .966 + h * .259, start = -band + t * (w + 2 * band);
        for (int row = 0; row < h; row++) {
            double middle = start + band / 2.0 - (row + .5 - h / 2.0) * .268;
            stripe(g, x, y + row, w, middle - .07 * length / .966, middle, bright);
            stripe(g, x, y + row, w, middle + .01 * length / .966, middle + .055 * length / .966, soft);
        }
    }

    private static void stripe(GuiGraphics g, int x, int y, int w, double from, double to, int color) {
        int a = (int) Math.max(0, Math.round(from)), b = (int) Math.min(w, Math.round(to));
        if (b > a) g.fill(x + a, y, x + b, y + 1, color);
    }

    /** Moves in whole pixels of the monitor, so that nothing gets blurry. */
    public static float snap(float units) {
        double scale = Minecraft.getInstance().getWindow().getGuiScale();
        return (float) (Math.round(units * scale) / scale);
    }
}
