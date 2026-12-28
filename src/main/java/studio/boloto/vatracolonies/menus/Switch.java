package studio.boloto.vatracolonies.menus;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.CommonComponents;

/** On or off: a knob in a small box, with the word next to it. */
final class Switch extends Wood {
    private final BooleanSupplier now;
    private final Consumer<Boolean> change;
    private boolean on;
    private long moved = -1000;

    Switch(int x, int y, BooleanSupplier now, Consumer<Boolean> change) {
        super(x, y, 36, 18, CommonComponents.OPTION_OFF, () -> {});
        this.now = now;
        this.change = change;
        read();
    }

    private void read() {
        on = now.getAsBoolean();
        setMessage(on ? CommonComponents.OPTION_ON : CommonComponents.OPTION_OFF);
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
    protected void act() {
        change.accept(!on);
        boolean before = on;
        read();
        if (on != before) moved = Motion.now();
    }

    @Override
    protected void draw(GuiGraphics g, int mouseX, int mouseY) {
        boolean bright = on && active;
        g.fill(0, 0, 36, 18, 0xFF1C0400);
        g.fill(1, 1, 35, 17, lit() ? Art.GOLD : 0xFF845937);
        g.fill(2, 2, 34, 16, bright ? Art.WAX : 0xFF351406);
        float part = (float) Math.floor(Motion.part(moved, 0, 120) * 4) / 4;
        int x = Math.round(on ? 3 + 17 * part : 20 - 17 * part);
        g.fill(x, 3, x + 13, 15, bright ? 0xFF845937 : 0xFF363434);
        g.fill(x, 3, x + 12, 14, bright ? 0xFFFFE9A8 : 0xFFB5B0AC);
        g.fill(x + 1, 4, x + 12, 14, bright ? 0xFFE0AC48 : 0xFF6F6E6E);
        String word = getMessage().getString();
        Art.text(g, word, -6 - Minecraft.getInstance().font.width(word), 5, 0xFF845937, 0);
    }
}
