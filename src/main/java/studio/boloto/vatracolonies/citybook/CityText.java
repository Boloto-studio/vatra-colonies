package studio.boloto.vatracolonies.citybook;

import com.ldtteam.blockui.PaneParams;
import com.ldtteam.blockui.controls.Text;

/** Text in the book's inks. The windows' code colours lines plain black, red, green and orange. */
public class CityText extends Text {
    static final int INK = 0x45230F, SOFT = 0x7A4F33, RED = 0x93171D, GREEN = 0x3C5C42, ORANGE = 0xA05A1C;

    public CityText(PaneParams params) {
        super(params);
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

    @Override
    public void setColors(int color) {
        super.setColors(ink(color));
    }
}
