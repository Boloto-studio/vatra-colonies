package studio.boloto.vatracolonies.menus;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

/** A wooden button for the game's item screens, which know nothing of our menus. It looks up what it should be each time it's drawn. */
public final class ItemButton extends TextButton {
    /** The width of all buttons beside the satchel. */
    public static final int WIDTH = 80;

    private final Consumer<ItemButton> look;

    public ItemButton(int x, int y, Component text, @Nullable Component tip, Runnable action, Consumer<ItemButton> look) {
        super(x, y, WIDTH, text, action);
        this.look = look;
        if (tip != null) setTooltip(Tooltip.create(tip));
        look.accept(this);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        // let go beside the button: our own menus hear of that, item screens don't
        if (!Minecraft.getInstance().mouseHandler.isLeftPressed()) letGo();
        look.accept(this);
        super.render(g, mouseX, mouseY, partialTick);
    }
}
