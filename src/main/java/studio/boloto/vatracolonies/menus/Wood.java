package studio.boloto.vatracolonies.menus;

import net.minecraft.client.InputType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.navigation.CommonInputs;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/** Anything made of wood that can be pressed. It lifts under the mouse, sinks while pressed and acts when let go. */
abstract class Wood extends AbstractWidget {
    @Nullable
    private static Wood held;

    private final Runnable action;
    /** Shown next to the mouse, also when the button can't be pressed. */
    @Nullable
    Component tip;
    /** Where it is drawn, seen from where it belongs: for the moment a menu comes in. */
    float shiftX, shiftY;
    /** Since when it is under the mouse or chosen with the keyboard; 0 when it isn't. */
    protected long litSince;

    Wood(int x, int y, int width, int height, Component text, Runnable action) {
        super(x, y, width, height, text);
        this.action = action;
    }

    Wood tip(@Nullable Component tip) {
        this.tip = tip;
        return this;
    }

    /** The screen calls this after every release of the mouse. */
    static void letGo() {
        held = null;
    }

    protected boolean lit() {
        return litSince != 0;
    }

    protected boolean pressed() {
        return held == this;
    }

    /** Whether it moves up under the mouse. Tabs, cards and switches stay where they are. */
    protected boolean lifts() {
        return true;
    }

    /** For tabs: whether this is the open one. Null for everything else. */
    @Nullable
    Boolean tab() {
        return null;
    }

    /** What the setting is called that this changes, for the narrator. */
    @Nullable
    Component setting;

    @Override
    protected net.minecraft.network.chat.MutableComponent createNarrationMessage() {
        return super.createNarrationMessage().copy().append(setting == null ? Component.empty() : Component.literal(", ").append(setting));
    }

    /** Milliseconds since it lit up. */
    protected float glowing() {
        return Motion.now() - litSince;
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        // a click also gives focus, but only the keyboard should make a button look chosen
        boolean lit = active && (isHovered() || isFocused() && Minecraft.getInstance().getLastInputType() != InputType.MOUSE);
        if (!lit) litSince = 0;
        else if (litSince == 0) litSince = Math.max(1, Motion.now());
        g.pose().pushPose();
        g.pose().translate(Art.snap(getX() + shiftX), Art.snap(getY() + shiftY) + (pressed() ? 1 : lit && lifts() && !Motion.still() ? -1 : 0), 0);
        if (pressed()) g.setColor(.85f, .85f, .85f, 1);
        draw(g, mouseX - getX(), mouseY - getY());
        g.flush();
        g.setColor(1, 1, 1, 1);
        g.pose().popPose();
    }

    /** Draws it with its corner at 0, 0. */
    protected abstract void draw(GuiGraphics g, int mouseX, int mouseY);

    @Override
    public void onClick(double mouseX, double mouseY) {
        held = this;
    }

    @Override
    public void onRelease(double mouseX, double mouseY) {
        if (held != this) return;
        held = null;
        if (active && visible) act();
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (!active || !visible || !CommonInputs.selected(key)) return false;
        playDownSound(Minecraft.getInstance().getSoundManager());
        act();
        return true;
    }

    protected void act() {
        action.run();
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput out) {
        defaultButtonNarrationText(out);
        if (tip != null) out.add(NarratedElementType.HINT, tip);
    }
}
