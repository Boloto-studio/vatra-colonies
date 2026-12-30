package studio.boloto.vatracolonies.citybook;

import com.ldtteam.blockui.BOGuiGraphics;
import com.ldtteam.blockui.PaneParams;
import com.ldtteam.blockui.controls.Text;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.contents.TranslatableContents;

import java.util.Locale;

/** Text in the book's inks. The windows' code colours lines plain black, red, green and orange. */
public class CityText extends Text {
    static final int INK = 0x45230F, SOFT = 0x7A4F33, RED = 0x93171D, GREEN = 0x3C5C42, ORANGE = 0xA05A1C;

    /** Words that mean there is nothing to say, such as "0/0": then the line isn't drawn. */
    private final String without;

    public CityText(PaneParams params) {
        super(params);
        without = params.getString("without", "");
        if (!params.hasAttribute("color")) setColors(INK);
    }

    static int ink(int color) {
        int r = color >> 16 & 255, g = color >> 8 & 255, b = color & 255;
        if (r + g + b < 40 || r + g + b > 700) return INK;
        if (r > 180 && g < 60 && b < 60) return RED;
        if (g > 70 && r < 60 && b < 60) return GREEN;
        if (r > 200 && g > 120 && b < 60) return ORANGE;
        return color;
    }

    /** The boss bar pack puts pictures in the place of some creatures' names; here they need letters. */
    @Override
    public void setText(MutableComponent text) {
        if (text != null && text.getContents() instanceof TranslatableContents words && words.getKey().startsWith("entity.")
                && text.getString().chars().anyMatch(letter -> letter >= 0xE000 && letter < 0xF900)) {
            StringBuilder name = new StringBuilder();
            for (String word : words.getKey().substring(words.getKey().lastIndexOf('.') + 1).split("_")) {
                if (!word.isEmpty()) name.append(name.isEmpty() ? "" : " ").append(word.substring(0, 1).toUpperCase(Locale.ROOT)).append(word.substring(1));
            }
            text = Component.literal(name.toString());
        }
        super.setText(text);
    }

    @Override
    public void drawSelf(BOGuiGraphics g, double mx, double my) {
        if (without.isEmpty() || !getTextAsString().endsWith(without)) super.drawSelf(g, mx, my);
    }

    @Override
    public void setColors(int color) {
        super.setColors(ink(color));
    }
}
