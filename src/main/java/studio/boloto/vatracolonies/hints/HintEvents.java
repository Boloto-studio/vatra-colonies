package studio.boloto.vatracolonies.hints;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.client.event.RenderTooltipEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;
import studio.boloto.vatracolonies.VatraColonies;

/** Shows a screen's hints the first time it opens, takes over clicks while they play, and adds the "?" button. */
@Mod.EventBusSubscriber(modid = VatraColonies.MOD_ID, value = Dist.CLIENT)
public final class HintEvents {
    private static HintOverlay active;
    private static ScreenHints.Hints activeHints;
    /** The release of the click that closed the hints must not reach the screen either. */
    private static boolean swallowRelease;

    private HintEvents() {}

    @Mod.EventBusSubscriber(modid = VatraColonies.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class Setup {
        @SubscribeEvent
        public static void reloadListeners(RegisterClientReloadListenersEvent event) {
            event.registerReloadListener(ScreenHints.INSTANCE);
        }
    }

    @SubscribeEvent
    public static void init(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof AbstractContainerScreen<?> screen)) return;
        ScreenHints.Hints hints = ScreenHints.INSTANCE.find(screen);
        if (hints == null) return;
        int[] at = hints.button() != null ? hints.button() : new int[]{screen.getXSize() + 2, 2};
        event.addListener(new ReplayButton(screen.getGuiLeft() + at[0], screen.getGuiTop() + at[1], () -> start(screen, hints)));
        // init also runs when the window is resized, so hints already playing carry on
        if ((active == null || active.screen != screen) && HintConfig.SHOW.get() && !ScreenHints.INSTANCE.wasSeen(hints)) start(screen, hints);
    }

    private static void start(AbstractContainerScreen<?> screen, ScreenHints.Hints hints) {
        active = new HintOverlay(screen, hints);
        activeHints = hints;
    }

    private static void finish() {
        ScreenHints.INSTANCE.markSeen(activeHints);
        active = null;
    }

    private static boolean playing(ScreenEvent event) {
        return active != null && active.screen == event.getScreen();
    }

    @SubscribeEvent
    public static void closing(ScreenEvent.Closing event) {
        if (playing(event)) active = null;
        swallowRelease = false;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void render(ScreenEvent.Render.Post event) {
        if (playing(event)) active.render(event.getGuiGraphics());
    }

    @SubscribeEvent
    public static void tooltip(RenderTooltipEvent.Pre event) {
        if (active != null && active.screen == Minecraft.getInstance().screen) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void click(ScreenEvent.MouseButtonPressed.Pre event) {
        if (!playing(event)) return;
        if (!active.next()) finish();
        swallowRelease = true;
        event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void release(ScreenEvent.MouseButtonReleased.Pre event) {
        if (swallowRelease) event.setCanceled(true);
        swallowRelease = false;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void scroll(ScreenEvent.MouseScrolled.Pre event) {
        if (playing(event)) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void key(ScreenEvent.KeyPressed.Pre event) {
        if (!playing(event)) return;
        if (Minecraft.getInstance().options.keyInventory.matches(event.getKeyCode(), event.getScanCode())) return; // closes the screen as usual
        switch (event.getKeyCode()) {
            case GLFW.GLFW_KEY_ESCAPE -> finish();
            case GLFW.GLFW_KEY_SPACE, GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_RIGHT -> {
                if (!active.next()) finish();
            }
            default -> {}
        }
        event.setCanceled(true);
    }

    private static final class ReplayButton extends AbstractButton {
        private final Runnable action;

        ReplayButton(int x, int y, Runnable action) {
            super(x, y, 11, 12, Component.literal("?"));
            this.action = action;
            setTooltip(Tooltip.create(Component.translatable("vatracolonies.hints.replay")));
        }

        @Override
        public void onPress() {
            setFocused(false);
            action.run();
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            int x = getX(), y = getY();
            g.fill(x, y, x + width, y + height, 0xFF5E3C22);
            g.fill(x + 1, y + 1, x + width - 1, y + height - 1, isHoveredOrFocused() ? 0xFFF0B968 : 0xFFCFA186);
            g.fill(x + 2, y + 2, x + width - 2, y + height - 2, 0xFFFFDCC1);
            g.drawString(Minecraft.getInstance().font, "?", x + 3, y + 2, 0xFF93171D, false);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }
}
