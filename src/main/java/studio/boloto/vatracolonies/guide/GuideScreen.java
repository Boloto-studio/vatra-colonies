package studio.boloto.vatracolonies.guide;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import studio.boloto.vatracolonies.menus.MenuScreen;
import studio.boloto.vatracolonies.menus.ScreenSwap;

/** The whole crafting guide, opened from the pause menu. */
public final class GuideScreen extends MenuScreen implements studio.boloto.vatracolonies.deck.PadSpots {
    private final GuideBook book = new GuideBook(null);

    private GuideScreen(@Nullable Screen before) {
        super(ScreenSwap.Kind.GUIDE, Component.translatable("vatracolonies.menus.guide"), before);
    }

    public static void open(@Nullable Screen before) {
        try {
            Minecraft.getInstance().setScreen(new GuideScreen(before));
        } catch (RuntimeException | LinkageError e) {
            ScreenSwap.broken(ScreenSwap.Kind.GUIDE, e);
        }
    }

    @Override
    protected void build() {}

    @Override
    protected void behind(GuiGraphics g) {
        g.fill(0, 0, width, height, 0xA8140A05);
    }

    @Override
    protected void below(GuiGraphics g, int mouseX, int mouseY) {
        List<ItemStack> stock = minecraft.player == null ? List.of() : minecraft.player.getInventory().items;
        g.pose().pushPose();
        book.draw(g, fit, mouseX, mouseY, stock);
        g.pose().popPose();
    }

    @Override
    protected void above(GuiGraphics g, int mouseX, int mouseY) {
        g.pose().pushPose();
        g.pose().translate(0, 0, 300);
        book.tip(g, fit);
        if (!book.tipStack().isEmpty()) g.renderTooltip(font, book.tipStack(), mouseX, mouseY);
        g.pose().popPose();
    }

    public boolean typing() {
        return book.typing();
    }

    @Override
    public void padSpots(Out out) {
        book.padSpots(out);
    }

    @Override
    public void tick() {
        book.tick();
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        return book.click(fit.toX(x), fit.toY(y), button);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double amount) {
        return book.scroll(fit.toX(x), fit.toY(y), amount);
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        return book.key(key, scan, modifiers) || super.keyPressed(key, scan, modifiers);
    }

    @Override
    public boolean charTyped(char letter, int modifiers) {
        return book.letter(letter, modifiers);
    }
}
