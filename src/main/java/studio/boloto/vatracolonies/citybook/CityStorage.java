package studio.boloto.vatracolonies.citybook;

import com.minecolonies.api.inventory.container.ContainerCitizenInventory;
import com.minecolonies.core.client.gui.containers.*;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.Slot;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderNameTagEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import studio.boloto.vatracolonies.VatraColonies;
import studio.boloto.vatracolonies.body.BodyMenu;
import studio.boloto.vatracolonies.menus.Art;

import java.util.List;

/**
 * MineColonies' item screens as things: a rack, a trunk, a wardrobe, a grave, a workbench and a furnace, with the player's satchel below.
 * The slots stay where MineColonies puts them; the pictures (ui-kit/generated/city_v1) are cut so that every slot has its compartment, however
 * many there are. In the pictures the panel's corner is at 60, 60.
 */
@Mod.EventBusSubscriber(modid = VatraColonies.MOD_ID, value = Dist.CLIENT)
public final class CityStorage {
    private static final int AT = 60, W = 330, PALE = 0xFFF0CAB0;

    private CityStorage() {}

    private static ResourceLocation of(String name) {
        return new ResourceLocation(VatraColonies.MOD_ID, "textures/gui/storage/" + name + ".png");
    }

    /** The panel behind the slots. */
    public static void draw(GuiGraphics g, AbstractContainerScreen<?> screen, int mouseX, int mouseY) {
        int x = screen.getGuiLeft(), y = screen.getGuiTop();
        List<Slot> slots = screen.getMenu().slots;
        boolean citizen = screen instanceof WindowCitizenInventory;
        int stored = slots.size() - 36 - (citizen ? 4 : 0);
        int rows = Math.min(8, Math.max(1, stored / 9)), columns = stored / 9 <= 8 ? 9 : stored / 8 + 1;
        // the first of the player's own slots; their hotbar comes last
        int bagTop = slots.get(slots.size() - 36).y - 1;
        Art.see();
        if (screen instanceof WindowRack) shelves(g, of("rack"), 250, x, y, 17, rows, columns, 5, W);
        else if (screen instanceof WindowBuildingInventory) shelves(g, of("trunk"), 190, x, y, 17, rows, columns, 3, W);
        else if (screen instanceof WindowGrave) shelves(g, of("grave"), 190, x, y, 17, rows, columns, 3, W);
        else if (citizen) {
            shelves(g, of("citizen"), 190, x, y, 22, rows, 9, 3, AT + 173);
            g.blit(of("citizen"), x + 173, y - AT, AT + 173, 0, W - AT - 173, 190, W, 190);
        } else if (screen instanceof WindowCrafting crafting) bench(g, crafting.isCompleteCrafting() ? "craft" : "craft_small", x, y, bagTop);
        else if (screen instanceof WindowFurnaceCrafting) {
            bench(g, "furnace", x, y, bagTop);
            // on the note beside the furnace, one word below the other
            String[] words = I18n.get("gui.vatracolonies.citybook.teach.smelt").split(" ", 3);
            for (int k = 0; k < words.length; k++) Art.centered(g, words[k], x + 169, y + 40 + 10 * k, Art.INK, 0);
        } else card(g, slots, x, y);
        satchel(g, x - 40, y + bagTop - 128);
        if (citizen) unnamed(() -> WindowCitizenInventory.renderEntityInInventoryFollowsMouse(g, x + 197, y + 88, 30, x + 51 - mouseX, y + 25 - mouseY, ((ContainerCitizenInventory) screen.getMenu()).getEntity()));
    }

    private static boolean unnamed;

    /** Draws a citizen without the name over their head: the screen says it already. */
    static void unnamed(Runnable figure) {
        unnamed = true;
        try {
            figure.run();
        } finally {
            unnamed = false;
        }
    }

    @SubscribeEvent
    public static void onNameTag(RenderNameTagEvent event) {
        if (unnamed) event.setResult(Event.Result.DENY);
    }

    /**
     * A picture with compartments, 9 across and {@code have} down, drawn with as many as there are.
     *
     * @param first where the first row's compartments start, below the panel's top
     * @param end   where the picture stops being shelves, for the trunk with the wardrobe beside it
     */
    private static void shelves(GuiGraphics g, ResourceLocation picture, int height, int x, int y, int first, int rows, int columns, int have, int end) {
        int top = AT + first, lastRow = top + 18 * (have - 1), side = AT + 7 + 18 * 8;
        band(g, picture, height, x, y - AT, 0, rows > 1 ? top + 18 : top, side, columns, end);
        for (int row = 1; row < rows - 1; row++) band(g, picture, height, x, y + first + 18 * row, top + 18, 18, side, columns, end);
        band(g, picture, height, x, y + first + 18 * (rows - 1), lastRow, height - lastRow, side, columns, end);
    }

    /** A strip of the picture, with its last but one column repeated if there are more than 9. */
    private static void band(GuiGraphics g, ResourceLocation picture, int height, int x, int y, int v, int h, int side, int columns, int end) {
        g.blit(picture, x - AT, y, 0, v, side, h, W, height);
        int more = columns - 9;
        for (int k = 0; k < more; k++) g.blit(picture, x - AT + side + 18 * k, y, side - 18, v, 18, h, W, height);
        g.blit(picture, x - AT + side + 18 * more, y, side, v, end - side, h, W, height);
    }

    /** The workbench or the furnace, cut off behind the satchel so that nothing shows below it. */
    private static void bench(GuiGraphics g, String picture, int x, int y, int bagTop) {
        g.blit(of(picture), x - AT, y - AT, 0, 0, W, AT + bagTop + 29, W, 190);
    }

    /** A dead body's things on the ground, with the player's satchel below. */
    public static void body(GuiGraphics g, int x, int y) {
        Art.see();
        g.blit(of("body"), x - AT, y - AT, 0, 0, 380, 215, 380, 215);
        satchel(g, x + BodyMenu.BAGS_X - 40, y + 138 - 128);
    }

    private static void satchel(GuiGraphics g, int x, int y) {
        RenderSystem.setShaderColor(0, 0, 0, .3f);
        for (int up = 1; up <= 3; up++) g.blit(of("satchel"), x, y - up, 0, 0, 256, 160, 256, 256);
        RenderSystem.setShaderColor(1, 1, 1, 1);
        g.blit(of("satchel"), x, y, 0, 0, 256, 256, 256, 256);
    }

    /** A card pinned to a board, for what to brew. */
    private static void card(GuiGraphics g, List<Slot> slots, int x, int y) {
        Art.panel(g, Art.WOOD, x - 14, y - 22, 204, 112);
        Art.panel(g, Art.PAPER, x - 4, y - 13, 184, 92);
        for (Slot slot : slots.subList(0, slots.size() - 36)) {
            int sx = x + slot.x, sy = y + slot.y;
            g.fill(sx - 1, sy - 1, sx + 17, sy + 17, 0xFF7A4F33);
            g.fill(sx, sy, sx + 16, sy + 16, 0xFFF0CAB0);
            g.fill(sx, sy, sx + 16, sy + 1, 0xFFCFA186);
        }
        for (int pin : new int[]{x - 9, x + 179}) {
            g.fill(pin, y - 17, pin + 5, y - 12, 0xFF280902);
            g.fill(pin + 1, y - 16, pin + 4, y - 13, 0xFFE0AC48);
        }
        Art.centered(g, I18n.get("gui.vatracolonies.citybook.teach.brew"), x + 88, y - 2, 0xFF93171D, 0);
    }

    /** The screen's name, on the thing itself. Drawn with the panel's corner as the origin. */
    public static void labels(GuiGraphics g, AbstractContainerScreen<?> screen) {
        if (screen instanceof WindowCitizenInventory) {
            Art.text(g, Art.shorten(((ContainerCitizenInventory) screen.getMenu()).getDisplayName(), 100), 10, 4, PALE, Art.DARK);
        } else if (screen instanceof WindowRack) {
            Art.centered(g, Art.shorten(screen.getTitle().getString(), 60), 88, 2, Art.INK, 0);
        } else if (screen instanceof WindowGrave) {
            String name = Art.shorten(screen.getTitle().getString(), 130);
            Art.text(g, name, 88 - Minecraft.getInstance().font.width(name) / 2f, 7, PALE, Art.DARK);
        } else if (screen instanceof WindowBuildingInventory) {
            Art.text(g, Art.shorten(screen.getTitle().getString(), 74), 10, -1, PALE, Art.DARK);
        }
    }
}
