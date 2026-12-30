package studio.boloto.vatracolonies.citybook;

import com.ldtteam.blockui.BOGuiGraphics;
import com.ldtteam.blockui.PaneParams;
import com.ldtteam.blockui.controls.ButtonImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.contents.TranslatableContents;
import studio.boloto.vatracolonies.menus.Art;

import java.util.Locale;

/**
 * A button drawn in our style. {@code board} in the layout says which: wood, red, link (words only), step (a small square), x (a small red
 * square), field (a list to choose from), option (a line of that list), row (a line that can be picked) or switch.
 * The windows' code goes on changing its words, and the pictures it sets only tell on, off and unavailable.
 */
public class CityButton extends ButtonImage {
    private final String look;

    public CityButton(PaneParams params) {
        super(params);
        look = params.getString("board", "wood");
    }

    private String words() {
        MutableComponent text = getText();
        return text == null ? "" : text.getString().replaceAll("\u00a7.", "");
    }

    /** Whether the words mean on; null if they mean something else. */
    private Boolean state() {
        if (image != null && image.getPath().contains("builder_button_mini")) return image.getPath().contains("_check");
        MutableComponent text = getText();
        if (text == null || !(text.getContents() instanceof TranslatableContents words)) return null;
        String key = words.getKey().toLowerCase(Locale.ROOT);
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
            default -> {
                boolean red = look.equals("red");
                Art.slices(g, Art.of(!able ? "button_off" : red ? lit ? "button_red_hover" : "button_red" : lit ? "button_hover" : "button"), x, y, width, height, 20, 0, 200, 20);
                centered(g, text, width - 18, !able ? 0xFFB5B0AC : lit ? 0xFFFFFFA0 : 0xFFFFFFFF, 0xFF3A2A20);
            }
        }
        g.flush();
    }
}
