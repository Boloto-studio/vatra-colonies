package studio.boloto.vatracolonies.deck;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.EventPriority;
import studio.boloto.vatracolonies.VatraColonies;
import studio.boloto.vatracolonies.menus.Art;

/** What the Deck's controls draw: the corners around what is lit up, the pointer, the line that says what the buttons do, the quick menu. */
final class DeckScreens {
    private static final ResourceLocation POINTER = new ResourceLocation(VatraColonies.MOD_ID, "textures/gui/deck/pointer.png");

    private DeckScreens() {}

    static void start() {
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, DeckScreens::onScreen);
        MinecraftForge.EVENT_BUS.addListener(DeckScreens::onWorld);
    }

    private static void onWorld(RenderGuiEvent.Post event) {
        if (Deck.running()) QuickMenu.draw(event.getGuiGraphics());
    }

    private static void onScreen(ScreenEvent.Render.Post event) {
        if (!Deck.running() || Deck.keyboard()) return;
        GuiGraphics g = event.getGuiGraphics();
        Screen screen = event.getScreen();
        // over everything, however far forward a window draws itself
        g.flush();
        com.mojang.blaze3d.systems.RenderSystem.clear(org.lwjgl.opengl.GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
        g.pose().pushPose();
        if (BuildPad.world(screen)) pointer(g, BuildPad.pointerX(), BuildPad.pointerY());
        else if (!DeckKeyboard.open()) {
            Target at = ScreenPad.at();
            if (at != null && !TouchHand.down()) corners(g, at);
            if (ScreenPad.free()) pointer(g, VirtualMouse.x(), VirtualMouse.y());
        }
        ring(g);
        if (DeckConfig.hints.get() && !Targets.waiting(screen)) hints(g, screen);
        g.pose().popPose();
        DeckKeyboard.draw(g);
    }

    private static void pointer(GuiGraphics g, double x, double y) {
        com.mojang.blaze3d.systems.RenderSystem.enableBlend();
        g.pose().pushPose();
        g.pose().translate(Art.snap((float) x), Art.snap((float) y), 50);
        g.blit(POINTER, 0, 0, 0, 0, 13, 16, 13, 16);
        g.pose().popPose();
    }

    /** Golden corners that breathe a little. */
    private static void corners(GuiGraphics g, Target at) {
        float out = 2 + (float) Math.abs(Math.sin(System.nanoTime() / 4.5e8)) * 1.2F;
        int arm = (int) Math.max(4, Math.min(9, Math.min(at.w(), at.h()) / 3));
        float x0 = Art.snap((float) at.x() - out), y0 = Art.snap((float) at.y() - out), x1 = Art.snap((float) (at.x() + at.w()) + out), y1 = Art.snap((float) (at.y() + at.h()) + out);
        for (int k = 0; k < 4; k++) {
            boolean right = (k & 1) != 0, low = k > 1;
            g.pose().pushPose();
            g.pose().translate(right ? x1 : x0, low ? y1 : y0, 0);
            g.pose().scale(right ? -1 : 1, low ? -1 : 1, 1);
            com.mojang.blaze3d.systems.RenderSystem.disableCull(); // two of them are mirrored
            g.fill(-1, -1, arm + 1, 3, Art.DARK);
            g.fill(-1, -1, 3, arm + 1, Art.DARK);
            g.fill(0, 0, arm, 2, 0xFFFFD76A);
            g.fill(0, 0, 2, arm, 0xFFFFD76A);
            g.flush();
            com.mojang.blaze3d.systems.RenderSystem.enableCull();
            g.pose().popPose();
        }
    }

    /** Fills up round the finger until it holds the stack. */
    private static void ring(GuiGraphics g) {
        float part = TouchHand.waited();
        if (part < 0) return;
        int dots = 24;
        for (int k = 0; k < dots; k++) {
            double angle = 2 * Math.PI * k / dots;
            int x = (int) Math.round(TouchHand.x() + Math.sin(angle) * 22), y = (int) Math.round(TouchHand.y() - Math.cos(angle) * 22);
            g.fill(x - 2, y - 2, x + 3, y + 3, 0xB0280902);
            g.fill(x - 1, y - 1, x + 2, y + 2, k < part * dots ? 0xFFFFD76A : 0xFF845937);
        }
    }

    private static void hints(GuiGraphics g, Screen screen) {
        List<Object[]> all = ScreenPad.hints(screen);
        Font font = Minecraft.getInstance().font;
        int wide = 0;
        for (Object[] each : all) wide += DeckGlyphs.width((PadButton) each[0]) + (each[1] == null ? 1 : 3 + font.width(words(each)) + 9);
        int width = Minecraft.getInstance().getWindow().getGuiScaledWidth(), height = Minecraft.getInstance().getWindow().getGuiScaledHeight();
        float small = Math.min(1, (width - 8F) / (wide + 4));
        g.pose().pushPose();
        g.pose().translate((width - wide * small) / 2, DeckKeyboard.top() ? DeckKeyboard.end() : height - 16 * small, 0);
        g.pose().scale(small, small, 1);
        g.fill(-6, -1, wide - 2, 15, 0xC8140A05);
        int x = 0;
        for (Object[] each : all) {
            PadButton button = (PadButton) each[0];
            DeckGlyphs.draw(g, button, x, 0);
            x += DeckGlyphs.width(button) + (each[1] == null ? 1 : 3);
            if (each[1] == null) continue;
            Component words = words(each);
            g.drawString(font, words, x, 3, 0xFFF3DFC3, false);
            x += font.width(words) + 9;
        }
        g.pose().popPose();
    }

    private static Component words(Object[] hint) {
        return Component.translatable("vatracolonies.deck.hint." + hint[1]);
    }
}
