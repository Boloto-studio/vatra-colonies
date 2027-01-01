package studio.boloto.vatracolonies.citybook;

import com.ldtteam.blockui.BOGuiGraphics;
import com.ldtteam.blockui.Pane;
import com.ldtteam.blockui.PaneParams;
import com.ldtteam.blockui.controls.ButtonImage;
import com.ldtteam.blockui.controls.Text;
import com.ldtteam.blockui.util.cursor.Cursor;
import com.ldtteam.blockui.views.BOWindow;
import com.ldtteam.blockui.views.SwitchView;
import com.ldtteam.blockui.views.View;
import com.minecolonies.api.colony.ICitizenDataView;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.colony.IColonyView;
import com.minecolonies.api.colony.buildings.modules.IBuildingModuleView;
import com.minecolonies.api.colony.buildings.views.IBuildingView;
import com.minecolonies.core.client.gui.AbstractWindowModuleBuilding;
import com.minecolonies.core.client.gui.WindowHutAllInventory;
import com.minecolonies.core.client.gui.AbstractWindowSkeleton;
import com.minecolonies.core.client.gui.WindowHutNameEntry;
import com.minecolonies.core.client.gui.WindowInteraction;
import com.minecolonies.core.client.gui.citizen.*;
import com.minecolonies.core.client.gui.map.WindowColonyMap;
import com.minecolonies.core.client.gui.townhall.*;
import com.minecolonies.core.colony.buildings.moduleviews.*;
import com.minecolonies.core.colony.buildings.workerbuildings.BuildingTownHall;
import com.minecolonies.core.Network;
import com.minecolonies.core.network.messages.server.colony.citizen.RecallSingleCitizenMessage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraftforge.fml.ModList;
import studio.boloto.vatracolonies.menus.Art;
import studio.boloto.vatracolonies.menus.Book;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;
import java.util.stream.Stream;

/**
 * The open book behind a building's page. The left page names the building and lists what's in it, in place of MineColonies' tabs at the side;
 * the window's own buttons and lists lie on the right page. A layout may hold several pages, as views whose id starts with {@code part-}.
 */
public final class CityBook extends Pane implements studio.boloto.vatracolonies.deck.PadSpots {
    private static final int LEFT = 26, RIGHT = 258, TOP = 24, WIDE = 208, LIST = 56, LIST_END = 250, FOOT = 254;

    private interface Icon {
        void draw(GuiGraphics g, int x, int y);
    }

    private record Line(String key, String name, Icon icon, Supplier<String> value, Runnable open) {}

    /** The page opened last from a contents list, so that a window that comes back later still knows which one it is. */
    private static String lastPage = "";
    private static BlockPos lastBuilding;

    private final String heading, left;
    private final List<Line> lines = new ArrayList<>();
    private IBuildingView building;
    private ICitizenDataView citizen;
    private int listTop = LIST;
    private String page = "";
    /** How many chapters are scrolled away, and in whose book. */
    private static int scrolled;
    private static Object scrolledFor;
    private boolean settled;

    public CityBook(PaneParams params) {
        super(params);
        heading = params.getString("heading", "");
        left = params.getString("left", "");
    }

    // ---- what's in the book ----

    /** Called when a window has been made. Windows without our layout are left alone. */
    public static void fill(BOWindow window, IBuildingView building) {
        CityBook book = CityLayouts.book(window);
        if (book == null) return;
        // MineColonies' tabs at the side
        for (Pane pane : new ArrayList<>(window.getChildren())) {
            if (pane instanceof ButtonImage && (pane.getX() == -20 || pane.getX() == -15)) window.removeChild(pane);
        }
        book.building = building;
        if (building instanceof BuildingTownHall.View hall) book.city(hall);
        else book.building();
        if (window instanceof WindowHutAllInventory) book.page = "store";
        else if (window instanceof WindowMainPage) book.page = "city";
        else if (window instanceof WindowInfoPage) book.page = "works";
        else if (window instanceof WindowCitizenPage) book.page = "citizens";
        else if (window instanceof WindowPermissionsPage) book.page = "players";
        else if (window instanceof WindowAlliancePage) book.page = "allies";
        else if (window instanceof WindowStatsPage) book.page = "stats";
        else if (window instanceof WindowSettings) book.page = "settings";
        else if (window instanceof AbstractWindowModuleBuilding) book.page = "main";
        else if (building.getID().equals(lastBuilding)) book.page = lastPage;
        book.part(book.page);
    }

    /** The same for a citizen's pages. */
    public static void fill(BOWindow window, ICitizenDataView citizen) {
        CityBook book = CityLayouts.book(window);
        if (book == null) return;
        book.citizen = citizen;
        book.listTop = 98;
        book.add("about", item(Items.EXPERIENCE_BOTTLE), null, () -> new MainWindowCitizen(citizen));
        book.add("mood", item(Items.POPPY), () -> String.format(Locale.ROOT, "%.1f", citizen.getHappiness()), () -> new HappinessWindowCitizen(citizen));
        Pane job = window.findPaneByID("jobTab");
        if (job != null && job.isVisible()) book.add("job", item(Items.IRON_PICKAXE), null, () -> new JobWindowCitizen(citizen));
        book.add("family", item(Items.RED_BED), null, () -> new FamilyWindowCitizen(citizen));
        book.add("requests", item(Items.PAPER), null, () -> new RequestWindowCitizen(citizen));
        book.add("bag", item(Items.BUNDLE), null, () -> new MainWindowCitizen(citizen));
        book.page = window instanceof HappinessWindowCitizen ? "mood" : window instanceof JobWindowCitizen ? "job" : window instanceof FamilyWindowCitizen ? "family"
                : window instanceof RequestWindowCitizen ? "requests" : "about";
        book.part(book.page);
        if (window.findPaneByID("vatra-face") instanceof CityParts.Face face) face.citizen = citizen;
        if (window instanceof AbstractWindowSkeleton buttons && !(citizen.getWorkBuilding() == null)) {
            IBuildingView work = colony(citizen) == null ? null : colony(citizen).getBuilding(citizen.getWorkBuilding());
            if (work == null) return;
            buttons.registerButton("vatra-work", () -> work.openGui(false));
            buttons.registerButton("vatra-call", () -> Network.getNetwork().sendToServer(new RecallSingleCitizenMessage(work, citizen.getId())));
        }
    }

    ICitizenDataView citizen() {
        return citizen;
    }

    private static IColonyView colony(ICitizenDataView citizen) {
        return IColonyManager.getInstance().getColonyView(citizen.getColonyId(), Minecraft.getInstance().level.dimension());
    }

    private void building() {
        add("main", item(building.getBuildingType().getBuildingBlock()), null, building::getWindow);
        List<WorkerBuildingModuleView> workers = building.getModuleViews(WorkerBuildingModuleView.class).stream().filter(view -> !view.isPageVisible()).toList();
        // a warehouse has a place for its manager only from level 2
        boolean room = workers.stream().anyMatch(view -> view.getMaxInhabitants() > 0 || !view.getAssignedCitizens().isEmpty());
        if (room) {
            add("workers", item(Items.IRON_AXE), () -> of(workers.stream().mapToInt(view -> view.getAssignedCitizens().size()).sum(),
                    workers.stream().mapToInt(WorkerBuildingModuleView::getMaxInhabitants).max().orElse(0)), building::getWindow);
        }
        for (LivingBuildingModuleView home : building.getModuleViews(LivingBuildingModuleView.class)) {
            if (!room) add("home", item(Items.RED_BED), () -> of(home.getAssignedCitizens().size(), home.getMax()), building::getWindow);
        }
        boolean stored = false;
        for (IBuildingModuleView view : building.getAllModuleViews()) {
            if (!view.isPageVisible() || view.getDesc() != null && view.getDesc().endsWith("network_storage") && !networks()) continue;
            if (!stored && (view instanceof SettingsModuleView || view instanceof BuildingStatisticsModuleView)) stored = storage();
            module(view);
        }
        if (!stored) storage();
    }

    /** Whether a mod is there whose storage the page "Network Storage" could list. */
    private static boolean networks() {
        return Stream.of("ae2", "refinedstorage", "storagenetwork", "storagedrawers", "functionalstorage").anyMatch(ModList.get()::isLoaded);
    }

    private boolean storage() {
        return add("store", item(Items.BUNDLE), null, () -> new WindowHutAllInventory(building, null));
    }

    private void city(BuildingTownHall.View hall) {
        add("city", item(hall.getBuildingType().getBuildingBlock()), null, () -> new WindowMainPage(hall));
        add("works", item(Items.MAP), () -> "" + hall.getColony().getWorkOrders().size(), () -> new WindowInfoPage(hall));
        add("citizens", item(Items.LEATHER_CHESTPLATE), () -> "" + hall.getColony().getCitizens().size(), () -> new WindowCitizenPage(hall));
        add("mood", item(Items.POPPY), () -> String.format(Locale.ROOT, "%.1f", hall.getColony().getOverallHappiness()), () -> new WindowCitizenPage(hall));
        add("players", item(Items.NAME_TAG), () -> "" + hall.getColony().getPermissions().getPlayers().size(), () -> new WindowPermissionsPage(hall));
        add("ranks", item(Items.OAK_SIGN), null, () -> new WindowPermissionsPage(hall));
        add("open", item(Items.OAK_DOOR), null, () -> new WindowPermissionsPage(hall));
        add("allies", picture(Art.of("ic_alliance"), 16), null, () -> new WindowAlliancePage(hall));
        add("news", item(Items.BELL), null, () -> new WindowInfoPage(hall));
        add("settings", picture(modules("settings"), 20), null, () -> new WindowSettings(hall));
        add("stats", item(Items.WRITABLE_BOOK), null, () -> new WindowStatsPage(hall));
        add("map", item(Items.FILLED_MAP), null, () -> new WindowColonyMap(hall));
        for (IBuildingModuleView view : hall.getAllModuleViews()) if (view.isPageVisible()) module(view);
    }

    /** The three pages about rights are one window, which goes back to its first page whenever it opens. */
    private void turn() {
        if (!(window instanceof WindowPermissionsPage) || !(window.findPaneByID("pages") instanceof SwitchView pages)) return;
        String wanted = page.equals("ranks") ? "managePermissions" : page.equals("open") ? "freeBlockList" : "pageAddPlayer";
        if (pages.getCurrentView() == null || !pages.getCurrentView().getID().equals(wanted)) pages.setView(wanted);
    }

    /** Compatibility's button for smithing templates is put where MineColonies' old window had room. */
    private void smithing() {
        Pane button = window.findPaneByID("minecolonies_compatibility:smithing_template_inventory"), count = window.findPaneByID("recipestatus");
        if (button == null || button.getX() == RIGHT) return;
        button.setPosition(RIGHT, 242);
        button.setSize(100, 20);
        if (count != null) count.setVisible(false);
    }

    private void module(IBuildingModuleView view) {
        String key = view instanceof MinimumStockModuleView ? "stock" : view instanceof WarehouseOptionsModuleView ? "racks" : view instanceof UniversityResearchModuleView ? "research"
                : view instanceof MinerGuardAssignModuleView ? "guards" : view instanceof RestaurantMenuModuleView ? "menu" : view instanceof WorkOrderListModuleView ? "jobs"
                : view instanceof GraveyardManagementModuleView ? "graves" : view instanceof CourierAssignmentModuleView ? "couriers" : view instanceof FieldsModuleView ? "fields"
                : view instanceof EnchanterStationsModuleView ? "gather" : view instanceof MinerLevelManagementModuleView ? "levels" : view instanceof BuildingStatisticsModuleView ? "stats"
                : view instanceof RequestTaskModuleView ? "tasks" : view instanceof BuildingResourcesModuleView ? "materials"
                : view.getClass() == SettingsModuleView.class ? "settings" : null;
        ItemLike item = key == null ? null : switch (key) {
            case "stock" -> Items.BARREL;
            case "racks" -> Items.HOPPER;
            case "research" -> Items.BOOK;
            case "guards" -> Items.IRON_SWORD;
            case "menu" -> Items.COOKED_CHICKEN;
            case "jobs" -> Items.MAP;
            case "graves" -> Items.POPPY;
            case "couriers" -> Items.FEATHER;
            case "fields" -> Items.WHEAT;
            case "gather" -> Items.EXPERIENCE_BOTTLE;
            case "levels" -> Items.LADDER;
            case "stats" -> Items.WRITABLE_BOOK;
            case "tasks" -> Items.PAPER;
            case "materials" -> Items.OAK_PLANKS;
            default -> null;
        };
        String desc = view.getDesc() == null ? "" : view.getDesc().toLowerCase(Locale.US);
        String name = key != null ? words(key) : I18n.get(desc).replaceAll("\u00a7.|:\\s*$", "");
        Supplier<String> value = view instanceof MinimumStockModuleView stock ? () -> "" + stock.getStock().size()
                : view instanceof CraftingModuleView crafts ? () -> of(crafts.getRecipes().size(), crafts.getMaxRecipes()) : null;
        // two pages of one kind, such as two lists of items, each keep their own name
        String id = "module-" + desc + "-" + view.getIcon();
        lines.add(new Line(id, name, item != null ? item(item) : picture(modules(view.getIcon()), 20), value, () -> go(id, view.getWindow())));
    }

    private boolean add(String key, Icon icon, Supplier<String> value, Supplier<BOWindow> window) {
        lines.add(new Line(key, words(key), icon, value, () -> go(key, window.get())));
        return true;
    }

    private void go(String key, BOWindow window) {
        if (building != null) {
            lastPage = key;
            lastBuilding = building.getID();
        }
        CityBook book = CityLayouts.book(window);
        if (book != null) {
            book.page = key;
            book.part(key);
        }
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1));
        window.open();
    }

    /** Shows the views made for this page; the first ones if none are. */
    private void part(String key) {
        List<Pane> parts = window == null ? List.of() : ((View) window).getChildren().stream().map(child -> (Pane) child).filter(child -> child.getID().startsWith("part-")).toList();
        if (parts.isEmpty()) return;
        String wanted = parts.stream().anyMatch(pane -> pane.getID().equals("part-" + key)) ? "part-" + key : parts.get(0).getID();
        parts.forEach(pane -> pane.setVisible(pane.getID().equals(wanted)));
    }

    // ---- words and pictures ----

    private static String words(String key) {
        return I18n.get("gui.vatracolonies.citybook." + key);
    }

    private static String of(int some, int all) {
        return I18n.get("gui.vatracolonies.citybook.of", some, all);
    }

    private static ResourceLocation modules(String icon) {
        return new ResourceLocation("minecolonies", "textures/gui/modules/" + icon + ".png");
    }

    private static Icon item(ItemLike item) {
        ItemStack stack = new ItemStack(item);
        return (g, x, y) -> g.renderFakeItem(stack, x, y);
    }

    private static Icon picture(ResourceLocation texture, int size) {
        return (g, x, y) -> {
            Art.see();
            g.blit(texture, x, y, 16, 16, 0, 0, size, size, size, size);
        };
    }

    // ---- drawing ----

    /** How tall a chapter is. With many of them the list scrolls. */
    private int step() {
        return Math.min(26, Math.max(24, (LIST_END - listTop) / Math.max(1, lines.size())));
    }

    /** How many chapters fit. */
    private int shown() {
        return Math.min(lines.size(), (LIST_END - listTop) / step());
    }

    /** How many chapters the list can be scrolled down. */
    private int most() {
        return lines.size() - shown();
    }

    /** The first time a book shows up, the open chapter is in sight; after that the list stays where the player left it. */
    private void settle() {
        Object about = building != null ? building.getID() : citizen;
        if (!settled) {
            settled = true;
            if (about == null || !about.equals(scrolledFor)) scrolled = 0;
            scrolledFor = about;
            for (int k = 0; k < lines.size(); k++) {
                if (lines.get(k).key.equals(page)) scrolled = Math.max(k + 1 - shown(), Math.min(k, scrolled));
            }
        }
        scrolled = Math.max(0, Math.min(most(), scrolled));
    }

    @Override
    public boolean scrollInput(double wheel, double mx, double my) {
        if (most() == 0 || !over(mx, my, LEFT - 6, listTop, WIDE + 12, LIST_END - listTop)) return super.scrollInput(wheel, mx, my);
        scrolled = (int) Math.max(0, Math.min(most(), scrolled - Math.signum(wheel)));
        return true;
    }

    @Override
    public void padSpots(Out out) {
        out.add(468, 2, 20, 18);
        for (int row = scrolled; row < Math.min(lines.size(), scrolled + shown()); row++) out.add(LEFT - 3, listTop + (row - scrolled) * step(), WIDE + 6, step());
        String right = footLink();
        int wide = Minecraft.getInstance().font.width(right);
        if (!right.isEmpty()) out.add(LEFT + WIDE - wide - 2, FOOT - 3, wide + 4, 14);
    }

    /** From one chapter to the next. */
    @Override
    public boolean padTurn(int by) {
        for (int k = 0; k < lines.size(); k++) {
            if (!lines.get(k).key.equals(page)) continue;
            lines.get(Math.floorMod(k + by, lines.size())).open.run();
            return true;
        }
        return false;
    }

    private boolean over(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    /** The words at the foot of the left page that can be clicked. */
    private String footLink() {
        return building != null ? words("rename") : citizen != null && citizen.hasPendingInteractions() ? words("talk") : "";
    }

    private String lives() {
        IBuildingView home = citizen.getHomeBuilding() == null || colony(citizen) == null ? null : colony(citizen).getBuilding(citizen.getHomeBuilding());
        return home == null ? words("homeless") : I18n.get("gui.vatracolonies.citybook.lives", I18n.get(home.getBuildingDisplayName()));
    }

    private void headBuilding(BOGuiGraphics g, boolean hall) {
        int level = building.getBuildingLevel(), most = building.getBuildingMaxLevel(), beads = most * 12;
        Book.title(g, hall ? building.getColony().getName() : I18n.get(building.getBuildingDisplayName()), LEFT, TOP, WIDE - beads - 6);
        for (int k = 0; k < most; k++) {
            int bx = LEFT + WIDE - beads + 3 + k * 12, by = TOP + 5;
            if (k < level) {
                g.fill(bx, by, bx + 9, by + 8, 0xFF280902);
                g.fill(bx + 1, by + 1, bx + 8, by + 7, 0xFF93171D);
                g.fill(bx + 2, by + 1, bx + 5, by + 3, 0xFFCC443B);
            } else {
                g.fill(bx, by, bx + 9, by + 8, 0xFF936946);
                g.fill(bx + 1, by + 1, bx + 8, by + 7, 0xFFE8CDB4);
            }
        }
        Book.divider(g, LEFT, TOP + 19, WIDE);
    }

    private void headCitizen(BOGuiGraphics g) {
        Book.title(g, citizen.getName(), 76, TOP + 1, 132);
        String job = citizen.getJob().isEmpty() ? words(citizen.isChild() ? "child" : "nojob") : I18n.get(citizen.getJob());
        Art.text(g, Art.shorten(job, 132), 76, TOP + 24, 0xFF7A4F33, 0);
        Book.divider(g, LEFT, 70, WIDE);
        ResourceLocation icons = new ResourceLocation("textures/gui/icons.png");
        Art.see();
        g.blit(icons, LEFT, 82, 16, 0, 9, 9);
        g.blit(icons, LEFT, 82, 52, 0, 9, 9);
        g.blit(icons, LEFT + 106, 82, 52, 27, 9, 9);
        CityParts.meter(g, LEFT + 14, 83, 54, citizen.getHealth() / Math.max(1, citizen.getMaxHealth()), 0xFFB22520);
        Art.text(g, "" + Math.round(citizen.getHealth()), LEFT + 73, 82, 0xFF7A4F33, 0);
        CityParts.meter(g, LEFT + 120, 83, 60, citizen.getSaturation() / 20, 0xFFAD8854);
        Art.text(g, "" + (int) citizen.getSaturation(), LEFT + 185, 82, 0xFF7A4F33, 0);
    }

    @Override
    public void drawSelf(BOGuiGraphics g, double mx, double my) {
        turn();
        smithing();
        Book.open(g, 0, 0, 492, 294, 246);
        boolean close = over(mx, my, 468, 2, 20, 18);
        g.fill(468, 2, 488, 20, 0xFF280902);
        g.fill(469, 3, 487, 19, close ? 0xFFB22520 : 0xFF93171D);
        g.fill(469, 3, 487, 4, 0xFFCC443B);
        Art.text(g, "x", 475.5f, 6, 0xFFFFE9D0, 0);
        var font = Minecraft.getInstance().font;
        boolean hall = building instanceof BuildingTownHall.View;
        if (building != null) headBuilding(g, hall);
        else if (citizen != null) headCitizen(g);
        else {
            Book.title(g, words(left), LEFT, TOP, WIDE);
            Book.divider(g, LEFT, TOP + 19, WIDE);
        }
        settle();
        int step = step(), at = listTop, room = most() > 0 ? 7 : 0;
        for (Line line : lines.subList(scrolled, scrolled + shown())) {
            boolean on = line.key.equals(page), lit = over(mx, my, LEFT - 3, at, WIDE + 6 - room, step);
            if (on) g.fill(LEFT - 3, at, LEFT + WIDE + 3 - room, at + step - 1, 0xFF7D0D19);
            else if (lit) {
                g.fill(LEFT - 3, at, LEFT + WIDE + 3 - room, at + step - 1, 0xFFFFF0D8);
                g.setCursor(Cursor.HAND);
            }
            line.icon.draw(g, LEFT + 1, at + (step - 17) / 2);
            String value = line.value == null ? "" : line.value.get();
            int end = LEFT + WIDE - room - font.width(value) - 2, color = on ? 0xFFFFDCC1 : lit ? 0xFF93171D : Art.INK, y = at + (step - 9) / 2;
            String name = Art.shorten(line.name, end - LEFT - 26);
            Art.text(g, name, LEFT + 22, y, color, 0);
            Art.text(g, value, end, y, on ? 0xFFF0C25A : 0xFF7A4F33, 0);
            for (int dot = LEFT + 26 + font.width(name); dot < end - 4; dot += 4) g.fill(dot, y + 7, dot + 1, y + 8, on ? 0x88F0C25A : 0x887A4F33);
            at += step;
        }
        if (room > 0) {
            int tall = shown() * step, bar = tall * shown() / lines.size(), y = listTop + (tall - bar) * scrolled / most();
            g.fill(LEFT + WIDE - 1, listTop, LEFT + WIDE + 3, listTop + tall, 0xFFCFA186);
            g.fill(LEFT + WIDE - 1, y, LEFT + WIDE + 3, y + bar, 0xFF845937);
        }
        boolean link = false;
        String from = building == null ? citizen == null ? "" : lives() : hall ? I18n.get("gui.vatracolonies.citybook.mayor", building.getColony().getPermissions().getOwnerName())
                : I18n.get("gui.vatracolonies.citybook.part", building.getColony().getName());
        String right = footLink();
        int linkAt = LEFT + WIDE - font.width(right);
        Art.text(g, Art.shorten(from, linkAt - LEFT - 8), LEFT, FOOT, 0xFF7A4F33, 0);
        if (!right.isEmpty()) {
            link = over(mx, my, linkAt - 2, FOOT - 3, LEFT + WIDE + 4 - linkAt, 14);
            Art.text(g, right, linkAt, FOOT, link ? 0xFF93171D : 0xFF7A4F33, 0);
        }
        if (link || close) g.setCursor(Cursor.HAND);

        String title = lines.stream().filter(line -> line.key.equals(page)).map(Line::name).findFirst().orElse(null);
        if (title == null && window.findPaneByID("desc") instanceof Text desc && !desc.getTextAsString().isBlank()) title = desc.getTextAsString();
        if (title == null) title = heading.isEmpty() ? "" : words(heading);
        Book.title(g, title.replaceAll("\u00a7.|:\\s*$", ""), RIGHT, TOP, WIDE);
        Book.divider(g, RIGHT, TOP + 19, WIDE);
        g.flush();
    }

    @Override
    public boolean handleClick(double mx, double my) {
        if (over(mx, my, 468, 2, 20, 18)) {
            window.close();
            return true;
        }
        int step = step(), row = (int) Math.floor((my - listTop) / step) + scrolled;
        if (my >= listTop && row < scrolled + shown() && mx >= LEFT - 3 && mx < LEFT + WIDE + 3 && row >= 0 && row < lines.size()) {
            lines.get(row).open.run();
            return true;
        }
        String right = footLink();
        int linkAt = LEFT + WIDE - Minecraft.getInstance().font.width(right);
        if (!right.isEmpty() && over(mx, my, linkAt - 2, FOOT - 3, LEFT + WIDE + 4 - linkAt, 14)) {
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1));
            if (building == null) new WindowInteraction(citizen).open();
            else if (building instanceof BuildingTownHall.View hall) new WindowTownHallNameEntry(hall.getColony()).open();
            else new WindowHutNameEntry(building).open();
            return true;
        }
        return false;
    }
}
