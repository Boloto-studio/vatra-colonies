package studio.boloto.vatracolonies.menu;

import net.minecraft.client.GameNarrator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;

/** The camp without any buttons while the character gets up and walks off; then the world or server the player picked starts loading. */
public final class DepartureScreen extends Screen {
    private static boolean joining;
    private final Runnable join;
    private boolean skip, gone;

    DepartureScreen(Runnable join) {
        super(GameNarrator.NO_TITLE);
        this.join = join;
        MenuScene.leave();
    }

    /**
     * Called at the start of the game's own "join this" methods.
     *
     * @param join runs the same method again; this time it isn't held up
     * @return true if the walk-off comes first and the method should stop here
     */
    public static boolean holdUp(Runnable join) {
        Minecraft mc = Minecraft.getInstance();
        if (joining || mc.level != null || !mc.isSameThread() || !MenuScene.isShowing() || !MenuConfig.on(MenuConfig.enabled) || !MenuConfig.on(MenuConfig.walkOff)) return false;
        mc.setScreen(new DepartureScreen(join));
        return true;
    }

    @Override
    public void tick() {
        // Joining replaces this screen, and Fabric's screen events crash if that happens during its tick, so it waits until the tick is over.
        if (gone || !skip && MenuScene.sinceLeaving() < Camper.WALK_TIME) return;
        gone = true;
        MenuScene.close();
        Minecraft.getInstance().tell(() -> {
            joining = true;
            try {
                join.run();
            } finally {
                joining = false;
            }
        });
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.flush();
        if (gone || !MenuScene.draw(true)) {
            g.fill(0, 0, width, height, 0xFF000000);
            skip = true;
        }
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        return skip = true;
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        return skip = true;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }
}
