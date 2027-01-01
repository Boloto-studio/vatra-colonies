package studio.boloto.vatracolonies.menus;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;

/** What the leather books have in common: the cover, the pages and what is written on them. */
public final class Book {
    static final ResourceLocation LEATHER = Art.of("panel_leather");
    static final int INK = Art.INK, SOFT = 0xFF7A4F33, RED = 0xFF93171D, GREEN = 0xFF3C5C42;

    /** Something 16 by 16. */
    interface Picture {
        void draw(GuiGraphics g, int x, int y);
    }

    static Picture item(ItemLike item) {
        return (g, x, y) -> g.renderFakeItem(new ItemStack(item), x, y);
    }

    static Picture picture(String name) {
        ResourceLocation texture = Art.of(name);
        return (g, x, y) -> Art.picture(g, texture, x, y, 16, 16);
    }

    /** The round and spiked frames of quests and skills. @param kind task (24 wide), goal (28) or challenge (32); @param state no, now or done */
    public static void node(GuiGraphics g, String kind, String state, int x, int y) {
        int size = size(kind);
        Art.picture(g, Art.of("frame_" + kind + "_" + state), x, y, size, size);
    }

    public static int size(String kind) {
        return kind.equals("challenge") ? 32 : kind.equals("goal") ? 28 : 24;
    }

    public static void seal(GuiGraphics g, int x, int y) {
        Art.picture(g, Art.of("seal"), x, y, 10, 10);
    }

    private Book() {}

    /** An open book: the cover, a stack of page edges and two pages. {@code split} is where the right page starts. */
    public static void open(GuiGraphics g, int x, int y, int w, int h, int split) {
        Art.panel(g, LEATHER, x, y, w, h);
        g.fill(x + 10, y + 17, x + w - 10, y + h - 14, 0xFF45230F);
        for (int k = x + 11; k < x + w - 11; k++) g.fill(k, y + 18, k + 1, y + h - 15, (k & 1) == 0 ? 0xFFCFA186 : 0xFFA97A58);
        Art.panel(g, Art.PAPER, x + 14, y + 12, split - x - 14, h - 28);
        Art.panel(g, Art.PAPER, split, y + 12, x + w - 14 - split, h - 28);
        int top = y + 14, bottom = y + h - 18;
        int[][] shade = {{12, 7, 0x268B5A3C}, {7, 3, 0x558B5A3C}, {3, 1, 0xAA6B3F27}};
        for (int[] s : shade) {
            g.fill(split - s[0], top, split - s[1], bottom, s[2]);
            g.fill(split + s[1], top, split + s[0], bottom, s[2]);
        }
        g.fill(split - 1, top, split + 1, bottom, Art.DARK);
        ribbon(g, split + 6, y + h - 18);
    }

    private static void ribbon(GuiGraphics g, int x, int y) {
        g.fill(x, y, x + 9, y + 22, 0xFF7D0D19);
        g.fill(x + 2, y, x + 7, y + 22, 0xFFB22520);
        for (int row = 0; row < 4; row++) {
            g.fill(x, y + 22 + row, x + 4 - row, y + 23 + row, 0xFF7D0D19);
            g.fill(x + 5 + row, y + 22 + row, x + 9, y + 23 + row, 0xFF7D0D19);
        }
    }

    public static void title(GuiGraphics g, String text, int x, int y, int room) {
        Font font = Minecraft.getInstance().font;
        float scale = font.width(text) * 2 <= room ? 2 : 1;
        g.pose().pushPose();
        g.pose().translate(x, scale == 2 ? y : y + 5, 0);
        g.pose().scale(scale, scale, 1);
        Art.text(g, scale == 1 ? Art.shorten(text, room) : text, 0, 0, INK, 0);
        g.pose().popPose();
    }

    public static void divider(GuiGraphics g, int x, int y, int w) {
        for (int done = 0; done < w; done += 160) g.blit(Art.DIVIDER, x + done, y, 0, 0, Math.min(160, w - done), 9, 160, 9); // the pattern repeats
    }

    static void line(GuiGraphics g, Component text, int x, int y, int color) {
        Art.text(g, text.getString(), x, y, color, 0);
    }

    public static void right(GuiGraphics g, String text, int x, int y, int color) {
        Art.text(g, text, x - Minecraft.getInstance().font.width(text), y, color, 0);
    }

    /** Several lines of text. @return where the next line would be */
    public static int words(GuiGraphics g, List<FormattedCharSequence> lines, int x, int y, int color) {
        for (FormattedCharSequence line : lines) {
            Art.text(g, line, x, y, color, 0);
            y += 10;
        }
        return y;
    }

    static void check(GuiGraphics g, int x, int y, boolean done) {
        g.fill(x, y, x + 9, y + 9, 0xFF936946);
        g.fill(x + 1, y + 1, x + 8, y + 8, 0xFFFFF0D8);
        if (done) g.fill(x + 2, y + 2, x + 7, y + 7, 0xFF4C6C52);
    }

    public static void frame(GuiGraphics g, int x, int y, int w, int h, int color) {
        g.fill(x, y, x + w, y + 1, color);
        g.fill(x, y + h - 1, x + w, y + h, color);
        g.fill(x, y + 1, x + 1, y + h - 1, color);
        g.fill(x + w - 1, y + 1, x + w, y + h - 1, color);
    }

    /** A leather bookmark at the left edge of a cover; the open page's is red and sticks out further. */
    static final class Mark extends Wood {
        private final Picture picture;
        private final boolean on;

        Mark(int x, int y, Picture picture, Component name, boolean on, Runnable action) {
            super(x, y, 30, 24, name, action);
            this.picture = picture;
            this.on = on;
            if (!on) tip = name; // it would cover the page's title
        }

        @Override
        Boolean tab() {
            return on;
        }

        @Override
        protected boolean lifts() {
            return false;
        }

        @Override
        protected void draw(GuiGraphics g, int mouseX, int mouseY) {
            int out = on ? -5 : lit() ? -2 : 0;
            g.fill(out, 0, 30, 24, Art.DARK);
            g.fill(out + 1, 1, 30, 23, on ? 0xFF93171D : lit() ? 0xFF7A4F33 : 0xFF683F23);
            g.fill(out + 1, 1, 30, 2, on ? 0xFFCC443B : 0xFF7A4F33);
            g.fill(out + 1, 22, 30, 23, on ? 0xFF7D0D19 : 0xFF45230F);
            picture.draw(g, out + 7, 4);
        }
    }

    /** A line of a list that can be picked. */
    static final class Row extends Wood {
        interface Look {
            void draw(GuiGraphics g, int w, int h);
        }

        private final boolean on;
        private final Look look;

        Row(int x, int y, int w, int h, Component name, boolean on, Look look, Runnable action) {
            super(x, y, w, h, name, action);
            this.on = on;
            this.look = look;
        }

        @Override
        protected boolean lifts() {
            return false;
        }

        @Override
        protected void draw(GuiGraphics g, int mouseX, int mouseY) {
            if (on || lit()) g.fill(0, 0, width, height, 0xFFFFF0D8);
            if (on) frame(g, 0, 0, width, height, RED);
            look.draw(g, width, height);
        }
    }

    /** A line of a list of contents: picture, name, dots, and what is to say about it at the end. */
    static final class Chapter extends Wood {
        private final Picture picture;
        private final java.util.function.Supplier<String> value;
        private final boolean on;

        Chapter(int x, int y, int w, int h, Picture picture, Component name, java.util.function.Supplier<String> value, boolean on, Runnable action) {
            super(x, y, w, h, name, action);
            this.picture = picture;
            this.value = value;
            this.on = on;
        }

        @Override
        protected boolean lifts() {
            return false;
        }

        @Override
        protected void draw(GuiGraphics g, int mouseX, int mouseY) {
            Font font = Minecraft.getInstance().font;
            if (on) {
                g.fill(0, 0, width, height, 0xFF600016);
                g.fill(1, 1, width - 1, height - 1, 0xFF7D0D19);
            } else if (lit()) g.fill(0, 0, width, height, 0xFFFFF0D8);
            picture.draw(g, 4, (height - 16) / 2);
            String end = value.get();
            int to = width - 5 - font.width(end), y = (height - 8) / 2;
            String name = Art.shorten(getMessage().getString(), to - 32);
            Art.text(g, name, 25, y, on ? Art.PALE_GOLD : lit() ? RED : INK, 0);
            Art.text(g, end, to, y, on ? 0xFFF0C25A : SOFT, 0);
            for (int dot = 29 + font.width(name); dot < to - 4; dot += 4) g.fill(dot, y + 7, dot + 1, y + 8, on ? 0x88F0C25A : 0x887A4F33);
        }
    }

    /** The red corner that closes a book. */
    static final class Close extends Wood {
        Close(int x, int y, Runnable action) {
            super(x, y, 19, 17, net.minecraft.network.chat.CommonComponents.GUI_DONE, action);
        }

        @Override
        protected boolean lifts() {
            return false;
        }

        @Override
        protected void draw(GuiGraphics g, int mouseX, int mouseY) {
            g.fill(0, 0, 19, 17, Art.DARK);
            g.fill(1, 1, 18, 16, lit() ? 0xFFB22520 : RED);
            g.fill(1, 1, 18, 2, 0xFFCC443B);
            g.fill(1, 15, 18, 16, 0xFF7D0D19);
            for (int k = 0; k < 5; k++) {
                g.fill(7 + k, 6 + k, 8 + k, 7 + k, 0xFFFFFFFF);
                g.fill(11 - k, 6 + k, 12 - k, 7 + k, 0xFFFFFFFF);
            }
        }
    }

    /** Where a list of more rows than fit is. */
    static void scrolled(GuiGraphics g, int x, int y, int tall, int first, int shown, int all) {
        if (all <= shown) return;
        int bar = Math.max(10, tall * shown / all), at = (tall - bar) * first / (all - shown);
        g.fill(x, y, x + 5, y + tall, 0xFFC79A78);
        g.fill(x + 1, y + 1, x + 4, y + tall - 1, 0xFFE8C5A4);
        g.fill(x, y + at, x + 5, y + at + bar, Art.DARK);
        g.fill(x + 1, y + at + 1, x + 4, y + at + bar - 1, 0xFF845937);
    }

    /** A bar that is filled up to a part. */
    static void bar(GuiGraphics g, int x, int y, int w, float part, int color) {
        g.fill(x - 1, y - 1, x + w + 1, y + 8, Art.DARK);
        g.fill(x, y, x + w, y + 7, INK);
        int to = x + Math.round(Math.min(1, part) * w);
        g.fill(x, y, to, y + 7, color);
        g.fill(x, y, to, y + 2, (color & 0xFEFEFE) / 2 + 0x7F7F7F | 0xFF000000);
    }
}
