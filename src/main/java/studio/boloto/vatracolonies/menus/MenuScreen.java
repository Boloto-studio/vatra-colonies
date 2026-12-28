package studio.boloto.vatracolonies.menus;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.jetbrains.annotations.Nullable;

/** A menu drawn for 640 by 360 units, see {@link Fit}. All positions in here are in those units. */
public abstract class MenuScreen extends Screen {
    private final ScreenSwap.Kind kind;
    @Nullable
    protected final Screen before;
    /** When it first showed up. */
    protected final long born = Motion.now();
    protected Fit fit = new Fit(1, 0, 0, Fit.W, Fit.H);
    private boolean failed;

    protected MenuScreen(ScreenSwap.Kind kind, Component title, @Nullable Screen before) {
        super(title);
        this.kind = kind;
        this.before = before;
    }

    /** Adds the buttons. Runs again when the window changes size. */
    protected abstract void build();

    /** Draws what is behind everything, over the whole window. */
    protected abstract void behind(GuiGraphics g);

    /** Draws what is below the buttons. */
    protected abstract void below(GuiGraphics g, int mouseX, int mouseY);

    /** How far below its place the whole menu is drawn, while it comes in. */
    protected float dropped() {
        return 0;
    }

    /** Draws what is above the buttons. */
    protected void above(GuiGraphics g, int mouseX, int mouseY) {}

    /** What to say next to the mouse, apart from the buttons' own tips. */
    @Nullable
    protected Component tipAt(int mouseX, int mouseY) {
        return null;
    }

    @Override
    protected final void init() {
        try {
            fit = Fit.of(width, height, true);
            build();
        } catch (Exception | LinkageError | AssertionError e) {
            fail(e);
        }
    }

    @Override
    public final void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        if (failed) return;
        PoseStack.Pose start = g.pose().last();
        int x = (int) Math.floor(fit.toX(mouseX)), y = (int) Math.floor(fit.toY(mouseY));
        try {
            behind(g);
            fit.push(g);
            g.pose().translate(0, dropped(), 0);
            below(g, x, y);
            super.render(g, x, y, partialTick);
            above(g, x, y);
            tip(g, x, y);
            g.pose().popPose();
        } catch (Exception | LinkageError | AssertionError e) {
            while (g.pose().last() != start && !g.pose().clear()) g.pose().popPose();
            RenderSystem.disableScissor();
            RenderSystem.setShaderColor(1, 1, 1, 1);
            fail(e);
        }
    }

    private void fail(Throwable e) {
        failed = true;
        ScreenSwap.giveUp(kind, before, e);
    }

    /** Whether the buttons' tips show up next to the mouse. */
    protected boolean tipsAtMouse() {
        return true;
    }

    private void tip(GuiGraphics g, int mouseX, int mouseY) {
        if (!tipsAtMouse()) return;
        Component tip = tipAt(mouseX, mouseY);
        for (GuiEventListener child : children()) if (child instanceof Wood wood && wood.visible && wood.isHovered() && wood.tip != null) tip = wood.tip;
        if (tip != null) tip(g, fit, tip, mouseX, mouseY);
    }

    public static void tip(GuiGraphics g, Fit fit, Component text, int mouseX, int mouseY) {
        var font = Minecraft.getInstance().font;
        List<FormattedCharSequence> lines = font.split(text, 210);
        int w = lines.stream().mapToInt(font::width).max().orElse(0) + 16, h = lines.size() * 10 + 11;
        int x = Math.max(fit.left() + 2, Math.min(fit.right() - 4 - w, mouseX + 8)), y = Math.max(fit.top() + 2, mouseY - 9 - h);
        g.pose().pushPose();
        g.pose().translate(0, 0, 400);
        Art.slices(g, Art.TOOLTIP, x, y, w, h, 6, 6, 32, 32);
        for (int i = 0; i < lines.size(); i++) Art.text(g, lines.get(i), x + 8, y + 6 + i * 10, Art.PALE_GOLD, 0);
        g.pose().popPose();
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        return super.mouseClicked(fit.toX(x), fit.toY(y), button);
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        boolean used = super.mouseReleased(fit.toX(x), fit.toY(y), button);
        Wood.letGo();
        return used;
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double moveX, double moveY) {
        return super.mouseDragged(fit.toX(x), fit.toY(y), button, moveX / fit.scale(), moveY / fit.scale());
    }

    @Override
    public boolean mouseScrolled(double x, double y, double amount) {
        return super.mouseScrolled(fit.toX(x), fit.toY(y), amount);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(before);
    }
}
