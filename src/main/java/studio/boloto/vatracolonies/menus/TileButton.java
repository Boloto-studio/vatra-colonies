package studio.boloto.vatracolonies.menus;

import com.mojang.blaze3d.systems.RenderSystem;
import java.util.function.IntSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** A small square board with an icon that lifts a little more than the board. Its name is shown next to the mouse, and below it if there's room. */
final class TileButton extends Wood {
    static final int SIZE = 26;
    private static final ResourceLocation PLAIN = Art.of("tile"), HOVER = Art.of("tile_hover");

    private final ResourceLocation icon;
    private boolean named;
    private IntSupplier count = () -> 0;

    TileButton(int x, int y, String icon, Component name, Runnable action) {
        super(x, y, SIZE, SIZE, name, action);
        this.icon = Art.icon(icon);
        tip = name;
    }

    @Override
    TileButton tip(Component tip) {
        super.tip(tip);
        return this;
    }

    /** Writes the name below the board. */
    TileButton named() {
        named = true;
        return this;
    }

    /** A number on a wax seal in the corner, while it is more than 0. */
    TileButton count(IntSupplier count) {
        this.count = count;
        return this;
    }

    @Override
    protected void draw(GuiGraphics g, int mouseX, int mouseY) {
        if (!active) RenderSystem.setShaderColor(.6f, .6f, .6f, 1);
        Art.picture(g, lit() ? HOVER : PLAIN, 0, 0, SIZE, SIZE);
        if (!active) RenderSystem.setShaderColor(.6f, .6f, .6f, .6f);
        Art.picture(g, icon, 5, lit() && !pressed() && !Motion.still() ? 3 : 4, 16, 16);
        if (!active) RenderSystem.setShaderColor(1, 1, 1, 1);
        if (named) Art.centered(g, Art.shorten(getMessage().getString(), 47), SIZE / 2f, 30, active ? 0xFFFFE2D8 : 0xFFB59A8C, Art.SHADOW);
        int number = count.getAsInt();
        if (number <= 0) return;
        String text = number > 99 ? "99+" : Integer.toString(number);
        int w = Math.max(11, Minecraft.getInstance().font.width(text) + 5), x = SIZE + 3 - w;
        g.fill(x - 1, -5, x + w + 1, 8, 0xFF450010);
        g.fill(x, -4, x + w, 7, 0xFFB22520);
        g.fill(x, -4, x + w, -3, 0xFFE0685A);
        Art.text(g, text, x + (w - Minecraft.getInstance().font.width(text) + 1) / 2f, -2, 0xFFFFFFFF, 0);
    }
}
