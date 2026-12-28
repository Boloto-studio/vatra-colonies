package studio.boloto.vatracolonies.menus;

import java.util.function.DoubleConsumer;
import java.util.function.DoubleFunction;
import java.util.function.DoubleSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/** A setting on a groove. Works with fractions; the setting itself says what they mean. */
final class Slider extends Wood {
    private static final int WIDTH = 170, KNOB = 8;

    private final DoubleFunction<Component> label;
    private final DoubleConsumer change;
    private final double step;
    private final boolean late;
    private double at;
    private boolean dragging;

    /**
     * @param step   the smallest change, as a fraction
     * @param late   for settings that take the game a moment: they only change when the mouse is let go
     */
    Slider(int x, int y, DoubleSupplier now, double step, DoubleFunction<Component> label, DoubleConsumer change, boolean late) {
        super(x, y, WIDTH, 20, Component.empty(), () -> {});
        this.label = label;
        this.change = change;
        this.step = step;
        this.late = late;
        at = Math.max(0, Math.min(1, now.getAsDouble()));
        setMessage(label.apply(at));
    }

    @Override
    protected boolean lifts() {
        return false;
    }

    @Override
    protected boolean pressed() {
        return false;
    }

    @Override
    protected void draw(GuiGraphics g, int mouseX, int mouseY) {
        boolean lit = lit() || dragging;
        Art.see();
        int row = lit ? 20 : 0, knob = (int) Math.round(at * (WIDTH - KNOB));
        g.blit(Art.SLIDER, 0, 0, 0, row, WIDTH - 20, 20, 256, 256);
        g.blit(Art.SLIDER, WIDTH - 20, 0, 180, row, 20, 20, 256, 256);
        if (active) {
            g.blit(Art.SLIDER, knob, 0, 0, lit ? 60 : 40, 4, 20, 256, 256);
            g.blit(Art.SLIDER, knob + 4, 0, 196, lit ? 60 : 40, 4, 20, 256, 256);
        }
        Art.centered(g, getMessage().getString(), WIDTH / 2f, 6, active ? 0xFFFFFFFF : 0xFFB5B0AC, Art.SHADOW);
    }

    private void move(double to, boolean apply) {
        double next = Math.max(0, Math.min(1, Math.round(to / step) * step));
        boolean moved = next != at;
        at = next;
        setMessage(label.apply(at));
        if (apply && moved) change.accept(at);
    }

    private void drag(double mouseX) {
        move((mouseX - getX() - KNOB / 2.0) / (WIDTH - KNOB), !late);
    }

    @Override
    public void onClick(double mouseX, double mouseY) {
        dragging = true;
        drag(mouseX);
    }

    @Override
    protected void onDrag(double mouseX, double mouseY, double moveX, double moveY) {
        if (dragging) drag(mouseX);
    }

    @Override
    public void onRelease(double mouseX, double mouseY) {
        finish();
    }

    /** The screen calls this after every release, since the mouse may be somewhere else by then. */
    void finish() {
        if (!dragging) return;
        dragging = false;
        if (late) change.accept(at);
        playDownSound(Minecraft.getInstance().getSoundManager());
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (!active || !visible || key != GLFW.GLFW_KEY_LEFT && key != GLFW.GLFW_KEY_RIGHT) return false;
        move(at + (key == GLFW.GLFW_KEY_LEFT ? -1 : 1) * Math.max(step, .02), true);
        return true;
    }

    @Override
    public void playDownSound(net.minecraft.client.sounds.SoundManager sounds) {
        if (!dragging) super.playDownSound(sounds);
    }
}
