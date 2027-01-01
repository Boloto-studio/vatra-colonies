package studio.boloto.vatracolonies.guide;

import com.mojang.blaze3d.systems.RenderSystem;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.ImageButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CraftingScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.recipebook.RecipeUpdateListener;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.RecipeBookMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderTooltipEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import studio.boloto.vatracolonies.VatraColonies;
import studio.boloto.vatracolonies.menus.Fit;
import studio.boloto.vatracolonies.menus.MenusConfig;
import studio.boloto.vatracolonies.menus.OtherMods;
import studio.boloto.vatracolonies.menus.ScreenSwap;

/** Puts the guide beside the crafting table and the inventory, where Minecraft's own recipe book would be. */
@Mod.EventBusSubscriber(modid = VatraColonies.MOD_ID, value = Dist.CLIENT)
public final class Beside {
    private static final ResourceLocation BUTTON = new ResourceLocation("textures/gui/recipe_button.png");
    /** Where the bookmarks begin and the page ends, in the book's own units. */
    private static final int FROM = 53, TO = 302;
    /** The resource pack's windows stand out this far at the sides. */
    private static final int EDGE = 12;
    private static final Field LEFT = ObfuscationReflectionHelper.findField(AbstractContainerScreen.class, "f_97735_");

    private static Object book;
    private static Screen on;
    private static Fit fit;
    /** Whether the mouse went down on the guide, so that letting it go isn't the crafting table's business. */
    private static boolean pressed, ours;

    private Beside() {}

    private static boolean usable() {
        return OtherMods.has("jei") && MenusConfig.guideOn();
    }

    private static GuideBook book() {
        return (GuideBook) book;
    }

    private static boolean here(Screen screen) {
        return book != null && screen == on;
    }

    private static void fail(Throwable e) {
        ScreenSwap.broken(ScreenSwap.Kind.GUIDE, e);
        book = null;
        RenderSystem.disableScissor();
    }

    /** The parts of the screen the guide is on. */
    static List<Rect2i> areas(Screen screen) {
        if (!here(screen)) return List.of();
        float k = fit.scale();
        List<Rect2i> all = new ArrayList<>();
        all.add(new Rect2i(Math.round(fit.x() + FROM * k), Math.round(fit.y() + 28 * k), Math.round((TO - FROM) * k), Math.round(304 * k)));
        if (book().picked()) all.add(new Rect2i(Math.round(fit.x() + 306 * k), Math.round(fit.y() + 28 * k), Math.round(247 * k), Math.round(304 * k)));
        return all;
    }

    /** For the Steam Deck's stick: what can be pressed in the guide, in the interface's units. */
    public static void padSpots(Screen screen, @org.jetbrains.annotations.Nullable studio.boloto.vatracolonies.deck.PadSpots.Out out) {
        if (out == null || !here(screen)) return;
        float k = fit.scale();
        book().padSpots((x, y, w, h) -> out.add(fit.x() + x * k, fit.y() + y * k, w * k, h * k));
    }

    public static boolean typing(Screen screen) {
        return here(screen) && book().typing();
    }

    /** How far the window was moved over for the guide. */
    public static int moved(AbstractContainerScreen<?> screen) {
        return here(screen) ? screen.getGuiLeft() - (screen.width - screen.getXSize()) / 2 : 0;
    }

    /** First, so that buttons other mods add to the window already find it in its new place. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void opened(ScreenEvent.Init.Post event) {
        Screen screen = event.getScreen();
        if (!(screen instanceof CraftingScreen) && !(screen instanceof InventoryScreen) || !usable()) return;
        try {
            AbstractContainerScreen<?> window = (AbstractContainerScreen<?>) screen;
            var usual = ((RecipeUpdateListener) screen).getRecipeBookComponent();
            if (usual.isVisible()) usual.toggleVisibility();
            ImageButton old = null;
            for (GuiEventListener each : event.getListenersList()) if (each instanceof ImageButton button && button.getWidth() == 20 && button.getHeight() == 18) old = button;
            if (old == null) return; // not the usual window
            int before = window.getGuiLeft(), dx = old.getX() - before, y = old.getY();
            boolean open = MenusConfig.guideBeside();
            int left = (screen.width - window.getXSize()) / 2;
            Fit size = Fit.of(screen.width, screen.height, true);
            if (open) {
                float k = size.scale();
                int start = Math.max(1, Math.round((screen.width - (TO - FROM) * k - window.getXSize() - 2 * EDGE) / 2));
                fit = new Fit(k, Math.round(start - FROM * k), size.y(), screen.width, screen.height);
                left = Math.min(screen.width - window.getXSize(), Math.round(start + (TO - FROM) * k) + EDGE);
                if (!here(screen)) book = null;
            }
            LEFT.setInt(window, left);
            // the button of the usual book; it isn't where it should be if that book was open
            dx = screen instanceof CraftingScreen ? 5 : 104;
            event.removeListener(old);
            ImageButton button = new ImageButton(left + dx, y, 20, 18, 0, 0, 19, BUTTON, pressed -> {
                MenusConfig.guideBeside(!open);
                screen.resize(Minecraft.getInstance(), screen.width, screen.height);
            });
            button.setTooltip(Tooltip.create(GuideBook.text(open ? "hide" : "show")));
            event.addListener(button);
            if (!open) book = null;
            else if (book == null) {
                RecipeBookMenu<?> menu = (RecipeBookMenu<?>) window.getMenu();
                book = new GuideBook(new int[]{menu.getGridWidth(), menu.getGridHeight()});
            }
            on = screen;
            pressed = false;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            fail(e);
        }
    }

    /** Custom NPCs keeps its tabs over the inventory by the screen's middle, wherever the window is, and sets them after everyone else. */
    @SubscribeEvent
    public static void tabs(ScreenEvent.Render.Pre event) {
        if (!here(event.getScreen()) || !(event.getScreen() instanceof AbstractContainerScreen<?> window)) return;
        int x = window.getGuiLeft();
        for (GuiEventListener each : window.children()) {
            if (!(each instanceof AbstractWidget tab) || !each.getClass().getName().startsWith("noppes.npcs.client.gui.player.tabs.")) continue;
            tab.setX(x);
            x += tab.getWidth();
        }
    }

    @SubscribeEvent
    public static void closed(ScreenEvent.Closing event) {
        if (!here(event.getScreen())) return;
        book = null;
        on = null;
    }

    private static List<ItemStack> stock(AbstractContainerScreen<?> window) {
        List<ItemStack> all = new ArrayList<>();
        for (Slot slot : GridFill.grid(window.getMenu())) all.add(slot.getItem());
        all.addAll(Minecraft.getInstance().player.getInventory().items);
        return all;
    }

    /** Last, over the window and JEI's lists. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void draw(ScreenEvent.Render.Post event) {
        if (!here(event.getScreen())) return;
        GuiGraphics g = event.getGuiGraphics();
        var start = g.pose().last();
        int x = (int) Math.floor(fit.toX(event.getMouseX())), y = (int) Math.floor(fit.toY(event.getMouseY()));
        ours = true;
        try {
            g.pose().pushPose();
            g.pose().translate(0, 0, 300);
            fit.push(g);
            g.pose().pushPose();
            book().draw(g, fit, x, y, stock((AbstractContainerScreen<?>) event.getScreen()));
            g.pose().popPose();
            g.pose().translate(0, 0, 300);
            book().tip(g, fit);
            g.pose().popPose();
            g.pose().translate(0, 0, 300);
            if (!book().tipStack().isEmpty()) g.renderTooltip(Minecraft.getInstance().font, book().tipStack(), event.getMouseX(), event.getMouseY());
            g.pose().popPose();
        } catch (RuntimeException | LinkageError e) {
            while (g.pose().last() != start && !g.pose().clear()) g.pose().popPose();
            fail(e);
        } finally {
            ours = false;
        }
    }

    /** No tooltips from what lies under the guide. */
    @SubscribeEvent
    public static void tooltip(RenderTooltipEvent.Pre event) {
        if (ours || !here(Minecraft.getInstance().screen)) return;
        var mouse = Minecraft.getInstance().mouseHandler;
        var window = Minecraft.getInstance().getWindow();
        double x = mouse.xpos() * window.getGuiScaledWidth() / window.getScreenWidth(), y = mouse.ypos() * window.getGuiScaledHeight() / window.getScreenHeight();
        if (book().covers(fit.toX(x), fit.toY(y))) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void press(ScreenEvent.MouseButtonPressed.Pre event) {
        if (!here(event.getScreen())) return;
        pressed = book().click(fit.toX(event.getMouseX()), fit.toY(event.getMouseY()), event.getButton());
        if (pressed) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void release(ScreenEvent.MouseButtonReleased.Pre event) {
        if (!pressed) return;
        pressed = false;
        event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void drag(ScreenEvent.MouseDragged.Pre event) {
        if (pressed) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void scroll(ScreenEvent.MouseScrolled.Pre event) {
        if (here(event.getScreen()) && book().scroll(fit.toX(event.getMouseX()), fit.toY(event.getMouseY()), event.getScrollDelta())) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void key(ScreenEvent.KeyPressed.Pre event) {
        if (here(event.getScreen()) && book().key(event.getKeyCode(), event.getScanCode(), event.getModifiers())) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void letter(ScreenEvent.CharacterTyped.Pre event) {
        if (here(event.getScreen()) && book().letter(event.getCodePoint(), event.getModifiers())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !OtherMods.has("jei") || !usable()) return;
        Index.work();
        if (book != null) book().tick();
    }

    /** Apart, so that JEI's classes are only looked for when it is there. */
    private static final class Index {
        static void work() {
            GuideIndex index = GuideIndex.current();
            if (index != null && Minecraft.getInstance().player != null) index.work(3_000_000);
        }
    }
}
