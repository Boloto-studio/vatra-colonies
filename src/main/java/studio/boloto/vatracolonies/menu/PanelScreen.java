package studio.boloto.vatracolonies.menu;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import org.jetbrains.annotations.Nullable;

/** A screen with one leather panel on the left, only as tall as what is in it. Built from top to bottom, then moved to the middle. */
public abstract class PanelScreen extends Screen {
    private record Line(FormattedCharSequence text, int y, int color) {}

    /** From the pack's menu parts. Without the pack, plain colours are used. */
    private static final ResourceLocation LEATHER = kit("panel_leather"), RED = kit("button_red"), RED_HOVER = kit("button_red_hover");
    protected static final ResourceLocation SLOT = kit("slot");
    protected static final int TEXT = 0xFFF3DFC3, SOFT = 0xFFC79F78, BAD = 0xFFFF9080, GOOD = 0xFFA6D48C;
    protected static final int EDGE = 6, PAD = 15, ROW = 23;

    @Nullable
    protected final Screen before = Minecraft.getInstance().screen;
    private final List<Line> lines = new ArrayList<>();
    protected int panel;
    protected boolean kit;
    private int panelTop, panelHeight;

    protected PanelScreen(Component title) {
        super(title);
    }

    private static ResourceLocation kit(String name) {
        return new ResourceLocation("vatra", "textures/gui/kit/" + name + ".png");
    }

    /** Puts everything in place, starting at top(). @return where the last thing ends */
    protected abstract int build();

    protected int panelWidth() {
        return 220;
    }

    @Override
    protected void init() {
        kit = minecraft.getResourceManager().getResource(LEATHER).isPresent();
        lines.clear();
        panel = Math.min(panelWidth(), width - 2 * EDGE);
        int end = build();
        panelHeight = Math.min(height - 2 * EDGE, end + PAD - EDGE);
        int down = Math.max(0, (height - panelHeight) / 2 - EDGE);
        panelTop = EDGE + down;
        lines.replaceAll(line -> new Line(line.text, line.y + down, line.color));
        for (GuiEventListener child : children()) if (child instanceof AbstractWidget widget) widget.setY(widget.getY() + down);
    }

    protected int left() {
        return EDGE + PAD;
    }

    protected int inner() {
        return panel - 2 * PAD;
    }

    protected static int top() {
        return EDGE + PAD;
    }

    /** The lowest a panel's contents can go. */
    protected int lowest() {
        return height - EDGE - PAD;
    }

    /** @return where the next thing goes */
    protected int write(Component text, int y, int color) {
        for (FormattedCharSequence line : font.split(text, inner())) {
            lines.add(new Line(line, y, color));
            y += 9;
        }
        return y;
    }

    protected int linesOf(Component text) {
        return 9 * font.split(text, inner()).size();
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        if (minecraft.level != null || !MenuScene.drawPlain(g)) renderBackground(g);
        if (kit) slices(g, LEATHER, EDGE, panelTop, panel, panelHeight, 12, 12, 64, 64);
        else g.fill(EDGE, panelTop, EDGE + panel, panelTop + panelHeight, 0xFF4A2512);
        for (Line line : lines) g.drawString(font, line.text, left(), line.y, line.color, false);
        super.render(g, mouseX, mouseY, partialTick);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(before);
    }

    /** Draws a picture at any size: corners stay as they are, edges and middle repeat. */
    private static void slices(GuiGraphics g, ResourceLocation texture, int x, int y, int w, int h, int borderX, int borderY, int textureW, int textureH) {
        for (int[] row : cuts(h, borderY, textureH)) {
            for (int[] column : cuts(w, borderX, textureW)) {
                g.blit(texture, x + column[0], y + row[0], column[1], row[1], column[2], row[2], textureW, textureH);
            }
        }
    }

    /** Pieces along one side: where it goes, where it is in the picture, how long. */
    private static List<int[]> cuts(int size, int border, int texture) {
        List<int[]> cuts = new ArrayList<>();
        cuts.add(new int[]{0, 0, border});
        int middle = texture - 2 * border;
        for (int at = border; at < size - border; at += middle) cuts.add(new int[]{at, border, Math.min(middle, size - border - at)});
        cuts.add(new int[]{size - border, texture - border, border});
        return cuts;
    }

    /** The main action, in wax red. */
    protected final class RedButton extends Button {
        public RedButton(int x, int y, int width, Component text, OnPress press) {
            super(x, y, width, 20, text, press, DEFAULT_NARRATION);
        }

        @Override
        public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            if (!kit || !active) {
                super.renderWidget(g, mouseX, mouseY, partialTick);
                return;
            }
            slices(g, isHoveredOrFocused() ? RED_HOVER : RED, getX(), getY(), width, height, 20, 4, 200, 20);
            renderString(g, font, isHoveredOrFocused() ? 0xFFFFFFA0 : 0xFFFFFFFF);
        }
    }
}
