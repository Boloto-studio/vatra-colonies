package studio.boloto.vatracolonies.menus;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/** Sandbox or story, before the game's own page for making a world. */
final class NewGameMenu extends MenuScreen {
    private static final int X = 28;

    NewGameMenu(@Nullable Screen before) {
        super(ScreenSwap.Kind.WORLDS, PauseMenu.text("new"), before);
    }

    @Override
    protected void build() {
        addRenderableWidget(new Card(X + 22, "sandbox", () -> CreateWorldScreen.openFresh(minecraft, this)));
        Card story = new Card(X + 210, "story", () -> {});
        story.active = false;
        addRenderableWidget(story);
        addRenderableWidget(new TextButton(X + 154, 262, 100, PauseMenu.text("worlds.back"), this::onClose));
    }

    @Override
    protected void behind(GuiGraphics g) {
        WorldsMenu.camp(this, g);
    }

    @Override
    protected void below(GuiGraphics g, int mouseX, int mouseY) {
        Art.panel(g, Book.LEATHER, X, 60, 408, 232);
    }

    private static final class Card extends Wood {
        private final String key;

        Card(int x, String key, Runnable action) {
            super(x, 76, 176, 176, PauseMenu.text("new." + key), action);
            this.key = key;
        }

        @Override
        protected void draw(GuiGraphics g, int mouseX, int mouseY) {
            if (lit() && !Motion.still()) g.pose().translate(0, -2, 0);
            Art.panel(g, Art.PAPER, 0, 0, width, height);
            g.fill(11, 11, 165, 91, Art.DARK);
            Art.see();
            g.blit(Art.of("new_" + key), 12, 12, 152, 78, 0, 0, 456, 234, 456, 234);
            Book.title(g, getMessage().getString(), 12, 97, 152);
            Book.words(g, net.minecraft.client.Minecraft.getInstance().font.split(PauseMenu.text("new." + key + ".text"), 152), 12, 117, Book.SOFT);
            Component go = PauseMenu.text("new." + key + ".go");
            Book.line(g, go, 12, 155, active ? Book.RED : Book.SOFT);
            if (!active) g.fill(3, 3, width - 3, height - 3, 0x66302018);
        }
    }
}
