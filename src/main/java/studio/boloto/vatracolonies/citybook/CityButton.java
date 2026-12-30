package studio.boloto.vatracolonies.citybook;

import com.ldtteam.blockui.BOGuiGraphics;
import com.ldtteam.blockui.PaneParams;
import com.ldtteam.blockui.controls.ButtonImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.fml.ModList;
import studio.boloto.vatracolonies.menus.Art;

import java.util.List;
import java.util.Locale;

/**
 * A button drawn in our style. {@code board} in the layout says which: wood, red, link (words only), step (a small square), x (a small red
 * square), field (a list to choose from), option (a line of that list), row (a line that can be picked), bag or switch.
 * The windows' code goes on changing its words, and the pictures it sets only tell on, off and unavailable.
 */
public class CityButton extends ButtonImage {
    private final String look;

    public CityButton(PaneParams params) {
        super(params);
        look = params.getString("board", "wood");
        // a button that another mod's code answers to
        if (params.hasAttribute("needs") && !ModList.get().isLoaded(params.getString("needs", ""))) setVisible(false);
    }

    private String words() {
        MutableComponent text = getText();
        return text == null ? "" : text.getString().replaceAll("\u00a7.", "");
    }

    /** Whether the words mean on; null if they mean something else. */
    private Boolean state() {
        if (image != null && image.getPath().contains("builder_button_mini")) return image.getPath().contains("_check");
        // the postbox and the repair list say so with signs
        if (words().equals("\u2713") || words().equals("O")) return true;
        if (words().equals("X")) return false;
        MutableComponent text = getText();
        if (text == null || !(text.getContents() instanceof TranslatableContents words)) return null;
        String key = words.getKey().toLowerCase(Locale.ROOT);
        if (key.equals("gui.yes") || key.endsWith("clear_on")) return true;
        if (key.equals("gui.no") || key.endsWith("clear_off")) return false;
        return key.endsWith("retrieveon") || key.endsWith(".on") ? Boolean.TRUE : key.endsWith("retrieveoff") || key.endsWith(".off") ? Boolean.FALSE : null;
    }

    private void centered(BOGuiGraphics g, String text, int room, int color, int shadow) {
        Font font = Minecraft.getInstance().font;
        float full = Math.max(1, font.width(text)), small = Math.max(.6f, Math.min(1, room / full));
        if (full * small > room) text = Art.shorten(text, (int) (room / small));
        float wide = font.width(text) * small;
        g.pose().pushPose();
        g.pose().translate(x + (width - wide) / 2, y + (height - 8 * small) / 2, 0);
        g.pose().scale(small, small, 1);
        Art.text(g, text, 0, 0, color, shadow);
        g.pose().popPose();
    }

    @Override
    public void drawSelf(BOGuiGraphics g, double mx, double my) {
        boolean lit = enabled && wasCursorInPane, able = enabled && (image == null || !image.getPath().contains("disabled"));
        String text = words();
        switch (look) {
            case "link" -> centered(g, text, width, !able ? 0xFFC79A78 : lit ? 0xFF93171D : 0xFF7A4F33, 0);
            case "step", "x" -> {
                boolean red = look.equals("x");
                g.fill(x, y, x + width, y + height, 0xFF280902);
                g.fill(x + 1, y + 1, x + width - 1, y + height - 1, !able ? 0xFFA98B76 : red ? lit ? 0xFFB22520 : 0xFF93171D : lit ? 0xFF936946 : 0xFF7A4F33);
                g.fill(x + 1, y + 1, x + width - 1, y + 2, !able ? 0xFFB99B86 : red ? 0xFFCC443B : 0xFFAD8854);
                centered(g, text, width - 2, 0xFFFFE9D0, 0);
            }
            case "field", "option" -> {
                g.fill(x, y, x + width, y + height, look.equals("option") ? 0xFFC79A78 : 0xFF936946);
                g.fill(x + 1, y + (look.equals("option") ? 0 : 1), x + width - 1, y + height - 1, lit ? 0xFFFFFFF0 : able ? 0xFFFFF0D8 : 0xFFE8CDB4);
                boolean arrow = look.equals("field");
                Art.text(g, Art.shorten(text, width - (arrow ? 18 : 8)), x + 4, y + (height - 8) / 2f, able ? Art.INK : 0xFFA97A58, 0);
                if (arrow) for (int k = 0; k < 3; k++) g.fill(x + width - 11 + k, y + height / 2 - 1 + k, x + width - 6 - k, y + height / 2 + k, 0xFF93171D);
            }
            case "row" -> {
                if (!enabled) g.fill(x, y, x + width, y + height, 0xFF7D0D19);
                else if (lit) g.fill(x, y, x + width, y + height, 0xFFFFF0D8);
                Art.text(g, Art.shorten(text, width - 12), x + 6, y + (height - 8) / 2f, !enabled ? 0xFFF0C25A : lit ? 0xFF93171D : Art.INK, 0);
            }
            case "switch" -> {
                Boolean on = state();
                if (on == null) {
                    centered(g, text, width, lit ? 0xFF93171D : 0xFF7A4F33, 0);
                    break;
                }
                g.fill(x, y, x + width, y + height, 0xFF280902);
                g.fill(x + 1, y + 1, x + width - 1, y + height - 1, !able ? 0xFFB9A08E : on ? lit ? 0xFF5C8062 : 0xFF4C6C52 : lit ? 0xFFD9AC8A : 0xFFC79A78);
                int half = width / 2, knob = on ? x + width - half : x;
                g.fill(knob, y, knob + half, y + height, 0xFF280902);
                g.fill(knob + 1, y + 1, knob + half - 1, y + height - 1, able ? on ? 0xFFFFE9A8 : 0xFFFFF0D8 : 0xFFE0CDB8);
            }
            case "bag" -> {
                CityRow.slot(g, x, y);
                if (lit) g.fill(x + 1, y + 1, x + 17, y + 17, 0xFFFFF0D8);
                g.renderFakeItem(new ItemStack(Items.BUNDLE), x + 1, y + 1);
            }
            default -> board(g, look.equals("red"), text, x, y, width, height, lit, able);
        }
        g.flush();
    }

    /** A wooden or red board with words, in two lines if it's tall. */
    public static void board(GuiGraphics g, boolean red, String text, int x, int y, int width, int height, boolean lit, boolean able) {
        Art.slices(g, Art.of(!able ? "button_off" : red ? lit ? "button_red_hover" : "button_red" : lit ? "button_hover" : "button"), x, y, width, height, 20, height == 20 ? 0 : 4, 200, 20);
        Font font = Minecraft.getInstance().font;
        int room = width - (width < 70 ? 10 : 18), color = !able ? 0xFFB5B0AC : lit ? 0xFFFFFFA0 : 0xFFFFFFFF;
        List<FormattedCharSequence> lines = height >= 26 ? font.split(Component.literal(text), room) : List.of();
        if (lines.size() > 1) {
            int shown = Math.min(lines.size(), (height - 4) / 10);
            for (int k = 0; k < shown; k++) Art.text(g, lines.get(k), x + (width - font.width(lines.get(k))) / 2f, y + (height - 10 * shown) / 2f + 1 + 10 * k, color, 0xFF3A2A20);
            return;
        }
        float full = Math.max(1, font.width(text)), small = Math.max(.6f, Math.min(1, room / full));
        if (full * small > room) text = Art.shorten(text, (int) (room / small));
        g.pose().pushPose();
        g.pose().translate(x + (width - font.width(text) * small) / 2, y + (height - 8 * small) / 2, 0);
        g.pose().scale(small, small, 1);
        Art.text(g, text, 0, 0, color, 0xFF3A2A20);
        g.pose().popPose();
    }
}
