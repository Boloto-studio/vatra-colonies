package studio.boloto.vatracolonies.citybook;

import com.ldtteam.blockui.BOGuiGraphics;
import com.ldtteam.blockui.PaneParams;
import com.ldtteam.blockui.Parsers;
import com.ldtteam.blockui.views.Box;

/** One line of a list: a hairline below it and, if the layout asks, a light square behind its item. */
public class CityRow extends Box {
    private int slotX = -1, slotY;

    public CityRow(PaneParams params) {
        super(params);
        params.applyShorthand("slot", Parsers.INT, 2, a -> {
            slotX = (Integer) a.get(0);
            slotY = (Integer) a.get(1);
        });
    }

    @Override
    public void drawSelf(BOGuiGraphics g, double mx, double my) {
        g.fill(x, y + height - 1, x + width, y + height, 0x44A97A58);
        if (slotX >= 0) slot(g, x + slotX, y + slotY);
        setLineWidth(0);
        super.drawSelf(g, mx, my);
    }

    static void slot(BOGuiGraphics g, int x, int y) {
        g.fill(x, y, x + 18, y + 18, 0xFFC79A78);
        g.fill(x + 1, y + 1, x + 17, y + 17, 0xFFF0CAB0);
    }
}
