package studio.boloto.vatracolonies.citybook;

import com.ldtteam.blockui.BOGuiGraphics;
import com.ldtteam.blockui.Pane;
import com.ldtteam.blockui.PaneParams;
import com.ldtteam.blockui.util.cursor.Cursor;
import com.minecolonies.api.colony.buildings.views.IBuildingView;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.world.item.ItemStack;
import studio.boloto.vatracolonies.menus.Art;
import studio.boloto.vatracolonies.menus.Book;

/** One sheet of paper in a leather frame, behind MineColonies' smaller windows. With {@code split} it's two columns. */
public final class CitySheet extends Pane {
    private final String heading, second;
    private final boolean line, close;
    private final int split;
    private IBuildingView building;

    public CitySheet(PaneParams params) {
        super(params);
        heading = params.getString("heading", "");
        second = params.getString("second", "");
        line = params.getBoolean("line", true);
        close = params.getBoolean("close", false);
        split = params.getInteger("split", 0);
    }

    /** The upgrade window shows which building it is about. */
    public void about(IBuildingView building) {
        this.building = building;
    }

    private boolean onClose(double mx, double my) {
        return close && mx >= width - 24 && mx < width - 4 && my >= 2 && my < 20;
    }

    @Override
    public void drawSelf(BOGuiGraphics g, double mx, double my) {
        Art.panel(g, Art.of("panel_leather"), 0, 0, width, height);
        Art.panel(g, Art.PAPER, 12, 12, width - 24, height - 24);
        int left = 22, room = (split > 0 ? split - 10 : width - 22) - left;
        if (!heading.isEmpty()) {
            Book.title(g, I18n.get("gui.vatracolonies.citybook." + heading), left, 17, room);
            if (line) Book.divider(g, left, 35, room);
        }
        if (split > 0) {
            g.fill(split, 16, split + 1, height - 16, 0x667A4F33);
            Book.title(g, I18n.get("gui.vatracolonies.citybook." + second), split + 10, 17, width - 22 - split - 10);
            Book.divider(g, split + 10, 35, width - 22 - split - 10);
        }
        if (building != null) {
            g.fill(left, 44, left + room, 44 + 72, 0xFF7A4F33);
            g.fill(left + 1, 45, left + room - 1, 44 + 71, 0xFFE8CDB4);
            g.pose().pushPose();
            g.pose().translate(left + room / 2f - 32, 48, 0);
            g.pose().scale(4, 4, 1);
            g.renderFakeItem(new ItemStack(building.getBuildingType().getBuildingBlock()), 0, 0);
            g.pose().popPose();
            int level = building.getBuildingLevel(), most = building.getBuildingMaxLevel();
            Art.text(g, Art.shorten(I18n.get(building.getBuildingDisplayName()), room), left, 124, 0xFF93171D, 0);
            Art.text(g, Art.shorten(level == 0 ? I18n.get("gui.vatracolonies.citybook.level.first") : level < most ? I18n.get("gui.vatracolonies.citybook.level.next", level, level + 1)
                    : I18n.get("gui.vatracolonies.citybook.level.top", level), room), left, 136, Art.INK, 0);
            Art.text(g, Art.shorten(I18n.get("gui.vatracolonies.citybook.style", building.getStructurePack()), room), left, 150, 0xFF7A4F33, 0);
        }
        if (close) {
            boolean lit = onClose(mx, my);
            g.fill(width - 24, 2, width - 5, 20, 0xFF280902);
            g.fill(width - 23, 3, width - 6, 19, lit ? 0xFFB22520 : 0xFF93171D);
            Art.text(g, "x", width - 17, 6, 0xFFFFE9D0, 0);
            if (lit) g.setCursor(Cursor.HAND);
        }
        g.flush();
    }

    @Override
    public boolean handleClick(double mx, double my) {
        if (!onClose(mx, my)) return false;
        window.close();
        return true;
    }
}
