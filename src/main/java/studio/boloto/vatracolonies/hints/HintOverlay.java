package studio.boloto.vatracolonies.hints;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.Slot;

import java.util.List;

/** Plays one screen's hints: dims the screen, slides a paper label in, draws its line and lights up the target. */
final class HintOverlay {
    private static final int GOLD = 0xF0B968, PAPER = 0xFFDCC1, PAPER_EDGE = 0xCFA186, LEATHER = 0x5E3C22, INK = 0x3A2A25, WAX = 0x93171D;
    private static final int DIM = 150, TEXT_WIDTH = 104, ENTRANCE_MS = 550;

    final AbstractContainerScreen<?> screen;
    private final ScreenHints.Hints hints;
    private int step;
    private long started = -1;

    HintOverlay(AbstractContainerScreen<?> screen, ScreenHints.Hints hints) {
        this.screen = screen;
        this.hints = hints;
    }

    /** @return false once the last step is done */
    boolean next() {
        if (progress() < 1) { // an early click finishes the entrance instead of skipping the step
            started = Util.getMillis() - ENTRANCE_MS;
            return true;
        }
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1f));
        started = -1;
        return ++step < hints.steps().size();
    }

    private float progress() {
        return started < 0 ? 0 : Math.min(1f, (Util.getMillis() - started) / (float) ENTRANCE_MS);
    }

    private static float ease(float t) {
        float rest = 1 - Mth.clamp(t, 0, 1);
        return 1 - rest * rest * rest;
    }

    private static int color(int rgb, float alpha) {
        return Math.round(Mth.clamp(alpha, 0, 1) * 255) << 24 | rgb;
    }

    void render(GuiGraphics g) {
        if (started < 0) started = Util.getMillis();
        float t = progress();
        ScreenHints.Step now = hints.steps().get(step);
        Font font = Minecraft.getInstance().font;

        int[] area = now.area();
        if (area == null) {
            if (now.slot() < 0 || now.slot() >= screen.getMenu().slots.size()) area = new int[]{0, 0, 0, 0};
            else {
                Slot slot = screen.getMenu().slots.get(now.slot());
                area = new int[]{slot.x - 1, slot.y - 1, 18, 18};
            }
        }
        int x0 = screen.getGuiLeft() + area[0], y0 = screen.getGuiTop() + area[1], x1 = x0 + area[2], y1 = y0 + area[3];

        g.pose().pushPose();
        g.pose().translate(0, 0, 600); // above items and tooltips
        int dim = (int) (DIM * (step == 0 ? ease(t * 2) : 1)) << 24 | 0x0A0400;
        g.fill(0, 0, screen.width, y0, dim);
        g.fill(0, y1, screen.width, screen.height, dim);
        g.fill(0, y0, x0, y1, dim);
        g.fill(x1, y0, screen.width, y1, dim);

        List<FormattedCharSequence> lines = font.split(Component.translatable(now.text()), TEXT_WIDTH);
        int w = lines.stream().mapToInt(font::width).max().orElse(0) + 21, h = lines.size() * 10 + 7;
        int lx = Mth.clamp(screen.getGuiLeft() + now.x(), 2, Math.max(2, screen.width - w - 2));
        int ly = Mth.clamp(screen.getGuiTop() + now.y(), 2, Math.max(2, screen.height - h - 2));

        line(g, lx, ly, w, h, x0 - 1, y0 - 1, x1 + 1, y1 + 1, ease((t - .3f) * 2.2f));
        if (t > .45f) {
            int grow = Math.round(6 * (1 - ease((t - .45f) * 2.5f)));
            g.renderOutline(x0 - 1 - grow, y0 - 1 - grow, x1 - x0 + 2 + 2 * grow, y1 - y0 + 2 + 2 * grow, color(GOLD, 1));
        }
        label(g, font, lines, lx + Math.round((1 - ease(t * 2.2f)) * (lx + w / 2 < (x0 + x1) / 2 ? -14 : 14)), ly, w, h, ease(t * 2.2f));
        footer(g, font);
        g.pose().popPose();
    }

    private void label(GuiGraphics g, Font font, List<FormattedCharSequence> lines, int x, int y, int w, int h, float alpha) {
        if (alpha < .1f) return; // the font ignores very low alpha and would flash
        g.fill(x, y, x + w, y + h, color(LEATHER, alpha));
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, color(PAPER_EDGE, alpha));
        g.fill(x + 2, y + 2, x + w - 2, y + h - 2, color(PAPER, alpha));
        g.drawString(font, String.valueOf(step + 1), x + 5, y + 4, color(WAX, alpha), false);
        g.fill(x + 13, y + 4, x + 14, y + h - 4, color(PAPER_EDGE, alpha));
        for (int i = 0; i < lines.size(); i++) g.drawString(font, lines.get(i), x + 17, y + 4 + i * 10, color(INK, alpha), false);
    }

    /** Straight where label and target face each other, otherwise with one corner. */
    private static void line(GuiGraphics g, int lx, int ly, int w, int h, int x0, int y0, int x1, int y1, float amount) {
        int left = Math.max(lx, x0), right = Math.min(lx + w, x1), top = Math.max(ly, y0), bottom = Math.min(ly + h, y1);
        if (right > left && bottom > top) return; // label lies on the target
        int ax, ay, bx, by, cy; // from a, round the corner at b, to (bx, cy)
        if (right - left > 3) {
            ax = bx = (left + right) / 2;
            ay = by = ly < y0 ? ly + h : ly - 1;
            cy = ly < y0 ? y0 : y1 - 1;
        } else if (bottom - top > 3) {
            ay = by = cy = (top + bottom) / 2;
            ax = lx < x0 ? lx + w : lx - 1;
            bx = lx < x0 ? x0 : x1 - 1;
        } else {
            ax = lx < x0 ? lx + w : lx - 1;
            ay = by = ly + h / 2;
            bx = (x0 + x1) / 2;
            cy = ly < y0 ? y0 : y1 - 1;
        }
        int first = Math.abs(bx - ax), second = Math.abs(cy - by), drawn = Math.round((first + second) * amount);
        if (drawn <= 0) return;
        int gold = color(GOLD, 1);
        if (first > 0) g.hLine(ax, ax + Integer.signum(bx - ax) * Math.min(first, drawn), ay, gold);
        // vLine leaves out both ends
        if (drawn > first && second > 0) {
            int end = by + Integer.signum(cy - by) * (drawn - first);
            g.vLine(bx, Math.min(by, end) - 1, Math.max(by, end) + 1, gold);
        }
    }

    private void footer(GuiGraphics g, Font font) {
        int count = hints.steps().size();
        Component text = Component.translatable(step < count - 1 ? "vatracolonies.hints.continue" : "vatracolonies.hints.finish");
        int w = count * 8 + 6 + font.width(text), x = (screen.width - w) / 2, y = screen.height - 14;
        g.fill(x - 6, y - 4, x + w + 6, y + 11, color(0x1C0400, .85f));
        for (int i = 0; i < count; i++) g.fill(x + i * 8, y + 2, x + i * 8 + 4, y + 6, color(i <= step ? GOLD : LEATHER, 1));
        g.drawString(font, text, x + count * 8 + 6, y, color(PAPER_EDGE, 1), false);
    }
}
