package studio.boloto.vatracolonies.citybook;

import com.ldtteam.blockui.BOGuiGraphics;
import com.ldtteam.blockui.Pane;
import com.ldtteam.blockui.PaneParams;
import com.ldtteam.blockui.controls.Button;
import com.ldtteam.blockui.util.cursor.Cursor;
import com.minecolonies.api.IMinecoloniesAPI;
import com.minecolonies.api.colony.buildings.views.IBuildingView;
import com.minecolonies.api.research.*;
import com.minecolonies.api.research.costs.IResearchCost;
import com.minecolonies.api.research.effects.IResearchEffect;
import com.minecolonies.api.research.util.ResearchConstants;
import com.minecolonies.api.research.util.ResearchState;
import com.minecolonies.core.client.gui.WindowResearchTree;
import com.minecolonies.core.client.gui.modules.UniversityModuleWindow;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.items.wrapper.InvWrapper;
import studio.boloto.vatracolonies.VatraColonies;
import studio.boloto.vatracolonies.menus.Art;
import studio.boloto.vatracolonies.menus.Book;

import java.util.*;

/**
 * The research tree as a map with round frames, and a page beside it about the one picked. MineColonies still builds its own tree, unseen;
 * starting and stopping clicks its buttons, so all its rules and messages stay as they are.
 */
public final class CityResearch extends Pane {
    private static final int MAP_X = 24, MAP_Y = 48, MAP_W = 292, MAP_H = 222, PAGE = 338, PAGE_W = 132, ACROSS = 42, DOWN = 46;

    private record Spot(IGlobalResearch research, int x, int y, Spot parent) {}

    /** Only there to cut the map off at its frame. */
    private static final class Cut extends Pane {
        void start(BOGuiGraphics g) {
            scissorsStart(g.pose(), MAP_W, MAP_H);
        }

        void end(BOGuiGraphics g) {
            scissorsEnd(g);
        }
    }

    private final Cut cut = new Cut();
    private final Map<ResourceLocation, Spot> spots = new LinkedHashMap<>();
    private final List<ResourceLocation> branches = new ArrayList<>();
    private WindowResearchTree tree;
    private UniversityModuleWindow university;
    private IBuildingView building;
    private ResourceLocation branch, picked;
    private double panX, panY;
    private int wide, tall, column;
    private boolean canTakeBack;

    public CityResearch(PaneParams params) {
        super(params);
        cut.setPosition(MAP_X, MAP_Y);
        cut.setSize(MAP_W, MAP_H);
    }

    public static void fill(WindowResearchTree window, ResourceLocation branch, IBuildingView building, UniversityModuleWindow university) {
        if (window.getChildren().get(0) instanceof CityResearch research) research.fill(window, building, university, branch);
    }

    private void fill(WindowResearchTree window, IBuildingView building, UniversityModuleWindow university, ResourceLocation branch) {
        tree = window;
        this.building = building;
        this.university = university;
        this.branch = branch;
        cut.setWindow(window);
        IGlobalResearchTree all = IGlobalResearchTree.getInstance();
        for (ResourceLocation each : all.getBranches()) {
            // a hidden branch shows up once something in it can be started
            if (each.equals(branch) || !all.getBranchData(each).getHidden() || all.getPrimaryResearch(each).stream()
                    .anyMatch(first -> all.isResearchRequirementsFulfilled(all.getResearch(each, first).getResearchRequirement(), building.getColony()))) branches.add(each);
        }
        branches.sort(Comparator.comparingInt(each -> all.getBranchData(each).getSortOrder()));
        lay(all.getPrimaryResearch(branch), 0, null);
        wide = Math.max(MAP_W, column * ACROSS + 24);
        tall = Math.max(MAP_H, spots.values().stream().mapToInt(Spot::y).max().orElse(0) + 40);
        Spot first = spots.values().stream().filter(spot -> state(spot.research) == ResearchState.IN_PROGRESS).findFirst()
                .or(() -> spots.values().stream().filter(spot -> state(spot.research) == null && open(spot)).findFirst())
                .or(() -> spots.values().stream().findFirst()).orElse(null);
        if (first != null) {
            pick(first.research.getId());
            pan(first.x - MAP_W / 2.0, first.y - MAP_H / 2.0);
        }
    }

    /** Places a row of research and what follows from each below it. @return the middle of the row */
    private int lay(List<ResourceLocation> row, int depth, Spot parent) {
        IGlobalResearchTree all = IGlobalResearchTree.getInstance();
        List<IGlobalResearch> shown = row.stream().map(id -> all.getResearch(branch, id)).filter(Objects::nonNull).filter(this::shown)
                .sorted(Comparator.comparingInt(IGlobalResearch::getSortOrder)).toList();
        int from = -1, to = -1;
        for (IGlobalResearch research : shown) {
            // the children first, since the parent stands in the middle above them; its place in the list is kept
            Spot[] self = new Spot[1];
            spots.put(research.getId(), null);
            int before = column, middle = research.getChildren().isEmpty() ? -1 : lay(research.getChildren(), depth + 1, null);
            if (middle < 0) {
                column = before + 1;
                middle = 12 + before * ACROSS + ACROSS / 2;
            }
            self[0] = new Spot(research, middle, 26 + depth * DOWN, null);
            spots.put(research.getId(), self[0]);
            if (from < 0) from = middle;
            to = middle;
        }
        if (depth == 0) {
            for (Map.Entry<ResourceLocation, Spot> each : spots.entrySet()) {
                Spot spot = each.getValue();
                each.setValue(new Spot(spot.research, spot.x, spot.y, spots.get(spot.research.getParent())));
            }
        }
        return from < 0 ? -1 : (from + to) / 2;
    }

    private boolean shown(IGlobalResearch research) {
        if (research.isHidden() && !IGlobalResearchTree.getInstance().isResearchRequirementsFulfilled(research.getResearchRequirement(), building.getColony())) return false;
        return !IMinecoloniesAPI.getInstance().getConfig().getServer().workersAlwaysWorkInRain.get() || research.getEffects().size() != 1
                || !research.getEffects().get(0).getId().equals(ResearchConstants.WORKING_IN_RAIN) || state(research) != null;
    }

    private ILocalResearchTree known() {
        return building.getColony().getResearchManager().getResearchTree();
    }

    private ResearchState state(IGlobalResearch research) {
        ILocalResearch local = known().getResearch(branch, research.getId());
        return local == null || local.getState() == ResearchState.NOT_STARTED ? null : local.getState();
    }

    /** MineColonies gives only what can be clicked the research's name as its id. */
    private Button button(ResourceLocation id) {
        Pane view = tree.findPaneByID("dragView");
        return view != null && view instanceof com.ldtteam.blockui.views.View inside && inside.findPaneByID(id.toString()) instanceof Button button ? button : null;
    }

    private boolean open(Spot spot) {
        return button(spot.research.getId()) != null;
    }

    private boolean busy() {
        return known().getResearchInProgress().size() >= building.getBuildingLevel();
    }

    private void pick(ResourceLocation id) {
        picked = id;
        canTakeBack = false;
        IGlobalResearch research = spots.get(id).research;
        if (state(research) == ResearchState.FINISHED && button(id) != null) {
            // finished research only answers a click with a way to take it back, if there is one
            tree.onButtonClicked(button(id));
            canTakeBack = tree.findPaneByID("undo:" + id) instanceof Button;
        }
    }

    private void pan(double x, double y) {
        panX = Mth.clamp(x, 0, Math.max(0, wide - MAP_W));
        panY = Mth.clamp(y, 0, Math.max(0, tall - MAP_H));
    }

    // ---- drawing ----

    private static MutableComponent text(TranslatableContents contents) {
        return MutableComponent.create(contents);
    }

    private static String words(String key, Object... args) {
        return I18n.get("gui.vatracolonies.citybook." + key, args);
    }

    private String branchName(int which) {
        return text(IGlobalResearchTree.getInstance().getBranchData(branches.get(which)).getName()).getString();
    }

    /** Where each tab starts, and where the last one ends: as wide as its words, with the room that's left shared out. */
    private int[] tabs() {
        var font = Minecraft.getInstance().font;
        int from = MAP_X + font.width(words("research")) + 8, words = 0;
        for (int k = 0; k < branches.size(); k++) words += font.width(branchName(k));
        int spare = Math.max(4, (MAP_X + MAP_W - from - words) / Math.max(1, branches.size()));
        int[] at = new int[branches.size() + 1];
        at[0] = from;
        for (int k = 0; k < branches.size(); k++) at[k + 1] = at[k] + font.width(branchName(k)) + spare;
        return at;
    }

    private Spot at(double mx, double my) {
        if (mx < MAP_X || mx >= MAP_X + MAP_W || my < MAP_Y || my >= MAP_Y + MAP_H) return null;
        double x = mx - MAP_X + panX, y = my - MAP_Y + panY;
        for (Spot spot : spots.values()) if (Math.abs(x - spot.x) <= 13 && Math.abs(y - spot.y) <= 13) return spot;
        return null;
    }

    private String action() {
        Spot spot = picked == null ? null : spots.get(picked);
        if (spot == null) return "";
        ResearchState state = state(spot.research);
        return state == null ? "start" : state == ResearchState.IN_PROGRESS ? "stop" : canTakeBack ? "takeback" : "";
    }

    private boolean ready() {
        return !action().equals("start") || open(spots.get(picked)) && !busy()
                && (Minecraft.getInstance().player.isCreative() || spots.get(picked).research.hasEnoughResources(new InvWrapper(Minecraft.getInstance().player.getInventory())));
    }

    private boolean onAction(double mx, double my) {
        return !action().isEmpty() && mx >= PAGE + 6 && mx < PAGE + PAGE_W - 6 && my >= 246 && my < 266;
    }

    @Override
    public void drawSelf(BOGuiGraphics g, double mx, double my) {
        Book.open(g, 0, 0, 492, 294, 326);
        if (tree == null) return;
        var font = Minecraft.getInstance().font;
        Art.text(g, words("research"), MAP_X, 29, Art.INK, 0);
        int[] tabs = tabs();
        for (int k = 0; k < branches.size(); k++) {
            int x = tabs[k], tab = tabs[k + 1] - x;
            boolean on = branches.get(k).equals(branch), lit = !on && mx >= x && mx < x + tab && my >= 24 && my < 42;
            if (on) g.fill(x, 24, x + tab - 2, 41, 0xFF7D0D19);
            else g.fill(x, 24, x + tab - 2, 41, lit ? 0xFFFFF0D8 : 0x55C79A78);
            Art.centered(g, branchName(k), x + (tab - 2) / 2f, 29, on ? 0xFFF0C25A : lit ? 0xFF93171D : Art.INK, 0);
            if (lit) g.setCursor(Cursor.HAND);
        }
        g.flush();
        cut.start(g);
        String place = branch.getPath();
        ResourceLocation ground = new ResourceLocation(VatraColonies.MOD_ID, "textures/gui/research/" + (List.of("civilian", "combat", "technology", "unlockable").contains(place) ? place : "unlockable") + ".png");
        Art.see();
        // the picture moves slower than the tree
        g.blit(ground, MAP_X - (int) (panX * (460 - MAP_W) / Math.max(1, wide - MAP_W)), MAP_Y - (int) (panY * (300 - MAP_H) / Math.max(1, tall - MAP_H)), 460, 300, 0, 0, 460, 300, 460, 300);
        g.pose().pushPose();
        g.pose().translate(MAP_X - Math.round(panX), MAP_Y - Math.round(panY), 0);
        for (Spot spot : spots.values()) {
            if (spot.parent == null) continue;
            boolean done = state(spot.research) == ResearchState.FINISHED, near = state(spot.parent.research) == ResearchState.FINISHED;
            int color = done ? 0xFF7D0D19 : near ? 0xFF7A4F33 : 0x997A4F33, half = done ? 1 : 0, bend = (spot.parent.y + spot.y) / 2;
            g.fill(spot.parent.x - half, spot.parent.y, spot.parent.x + 1 + half, bend + 1, color);
            g.fill(Math.min(spot.x, spot.parent.x) - half, bend - half, Math.max(spot.x, spot.parent.x) + 1 + half, bend + 1 + half, color);
            g.fill(spot.x - half, bend, spot.x + 1 + half, spot.y, color);
        }
        Spot over = at(mx, my);
        for (Spot spot : spots.values()) {
            ResearchState state = state(spot.research);
            if (spot.research.getId().equals(picked)) g.fill(spot.x - 15, spot.y - 15, spot.x + 15, spot.y + 15, 0xAAF0C25A);
            Book.node(g, "task", state == ResearchState.FINISHED ? "done" : state == ResearchState.IN_PROGRESS || open(spot) ? "now" : "no", spot.x - 12, spot.y - 12);
            icon(g, spot.research, spot.x - 8, spot.y - 8);
            if (state == ResearchState.IN_PROGRESS) CityParts.meter(g, spot.x - 12, spot.y + 13, 24, progress(spot.research), 0xFF4C6C52);
        }
        g.pose().popPose();
        g.flush();
        cut.end(g);
        Book.frame(g, MAP_X - 1, MAP_Y - 1, MAP_W + 2, MAP_H + 2, 0xFF7A4F33);
        if (over != null) {
            g.setCursor(Cursor.HAND);
            String name = text(over.research.getName()).getString();
            int w = font.width(name) + 8, x = Mth.clamp(over.x + MAP_X - (int) panX - w / 2, MAP_X, MAP_X + MAP_W - w), y = Math.max(MAP_Y, over.y + MAP_Y - (int) panY - 30);
            g.fill(x, y, x + w, y + 14, 0xFF280902);
            g.fill(x + 1, y + 1, x + w - 1, y + 13, 0xFFFFF0D8);
            Art.text(g, name, x + 4, y + 3, Art.INK, 0);
        }
        if (picked != null) page(g, spots.get(picked), mx, my);
        g.flush();
    }

    private double progress(IGlobalResearch research) {
        ILocalResearch local = known().getResearch(branch, research.getId());
        return local == null ? 0 : (local.getProgress() + 1.0) / Math.max(1, IGlobalResearchTree.getInstance().getBranchData(branch).getBaseTime(research.getDepth()));
    }

    private static void icon(BOGuiGraphics g, IGlobalResearch research, int x, int y) {
        ResourceLocation texture = research.getIconTextureResourceLocation();
        if (!research.getIconItemStack().isEmpty()) g.renderFakeItem(research.getIconItemStack(), x, y);
        else if (texture != null && !texture.getPath().isEmpty()) Art.picture(g, texture, x, y, 16, 16);
        else g.renderFakeItem(new ItemStack(Items.BOOK), x, y);
    }

    private void page(BOGuiGraphics g, Spot spot, double mx, double my) {
        var font = Minecraft.getInstance().font;
        IGlobalResearch research = spot.research;
        ResearchState state = state(research);
        int y = Book.words(g, clip(font.split(text(research.getName()), PAGE_W - 4), 2), PAGE, 24, 0xFF93171D) + 2;
        Book.divider(g, PAGE, y, PAGE_W);
        y += 13;
        Book.node(g, "task", state == ResearchState.FINISHED ? "done" : state != null || open(spot) ? "now" : "no", PAGE, y);
        icon(g, research, PAGE + 4, y + 4);
        Art.text(g, words(state == ResearchState.FINISHED ? "finished" : state != null ? "going" : open(spot) ? "canstart" : "notyet"), PAGE + 30, y + 3, state == ResearchState.FINISHED ? 0xFF3C5C42 : state != null || open(spot) ? 0xFF93171D : 0xFF7A4F33, 0);
        if (state == ResearchState.IN_PROGRESS) CityParts.meter(g, PAGE + 30, y + 14, PAGE_W - 32, progress(research), 0xFF4C6C52);
        else if (state == null) {
            double hours = IGlobalResearchTree.getInstance().getBranchData(branch).getHoursTime(research.getDepth());
            if (hours > 0 && !research.isInstant()) Art.text(g, words("takes", hours == Math.rint(hours) ? "" + (int) hours : String.format(Locale.ROOT, "%.1f", hours)), PAGE + 30, y + 14, 0xFF7A4F33, 0);
        }
        y += 32;
        Art.text(g, words("brings"), PAGE, y, 0xFF93171D, 0);
        y += 12;
        for (IResearchEffect<?> effect : research.getEffects()) if (y < 150) y = Book.words(g, clip(font.split(text(effect.getDesc()), PAGE_W), (160 - y) / 10), PAGE, y, Art.INK);
        if (state == null) {
            y += 4;
            if (!research.getCostList().isEmpty()) {
                Art.text(g, words("costs"), PAGE, y, 0xFF93171D, 0);
                y += 12;
                int k = 0;
                for (IResearchCost cost : research.getCostList()) {
                    if (cost.getItems().isEmpty() || k == 6) continue;
                    ItemStack stack = new ItemStack(cost.getItems().get((int) (System.currentTimeMillis() / 1500 % cost.getItems().size())), cost.getCount());
                    CityRow.slot(g, PAGE + 21 * k, y);
                    g.renderFakeItem(stack, PAGE + 21 * k + 1, y + 1);
                    g.renderItemDecorations(font, stack, PAGE + 21 * k + 1, y + 1);
                    k++;
                }
                y += 22;
            }
            List<Component> needs = new ArrayList<>();
            if (spot.parent != null && state(spot.parent.research) != ResearchState.FINISHED) needs.add(Component.literal(words("needsfirst", text(spot.parent.research.getName()).getString())));
            int level = Math.min(research.getDepth(), building.getBuildingMaxLevel());
            if (building.getBuildingLevel() < level && IGlobalResearchTree.getInstance().getBranchData(branch).getType() != ResearchBranchType.UNLOCKABLES) needs.add(Component.literal(words("needslevel", level)));
            for (IResearchRequirement need : research.getResearchRequirement()) if (!need.isFulfilled(building.getColony())) needs.add(need.getDesc());
            if (needs.isEmpty() && busy()) needs.add(Component.literal(words("busy")));
            for (Component need : needs) if (y < 232) y = Book.words(g, clip(font.split(need, PAGE_W), (242 - y) / 10), PAGE, y, 0xFF93171D);
        }
        if (!action().isEmpty()) {
            boolean lit = onAction(mx, my) && ready();
            CityButton.board(g, action().equals("start"), words("research." + action()), PAGE + 6, 246, PAGE_W - 12, 20, lit, ready());
            if (lit) g.setCursor(Cursor.HAND);
        }
    }

    private static <T> List<T> clip(List<T> lines, int most) {
        return lines.subList(0, Math.max(0, Math.min(lines.size(), most)));
    }

    // ---- clicks ----

    private static void click() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1));
    }

    @Override
    public boolean handleClick(double mx, double my) {
        if (tree == null) return false;
        int[] tabs = tabs();
        int which = -1;
        for (int k = 0; k < branches.size(); k++) if (mx >= tabs[k] && mx < tabs[k + 1]) which = k;
        if (my >= 24 && my < 42 && which >= 0) {
            if (!branches.get(which).equals(branch)) {
                Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1));
                new WindowResearchTree(branches.get(which), building, university).open();
            }
            return true;
        }
        Spot spot = at(mx, my);
        if (spot != null) {
            click();
            pick(spot.research.getId());
            return true;
        }
        if (!onAction(mx, my) || !ready()) return false;
        click();
        String action = action();
        Button button = button(picked);
        if (button == null) return true;
        tree.onButtonClicked(button);
        if (!action.equals("start") && tree.findPaneByID("undo:" + picked) instanceof Button undo) tree.onButtonClicked(undo);
        return true;
    }

    @Override
    public boolean onMouseDrag(double mx, double my, int speed, double dx, double dy) {
        if (mx < MAP_X || mx >= MAP_X + MAP_W || my < MAP_Y || my >= MAP_Y + MAP_H) return false;
        pan(panX - dx, panY - dy);
        return true;
    }

    @Override
    public boolean scrollInput(double wheel, double mx, double my) {
        if (mx < MAP_X || mx >= MAP_X + MAP_W || my < MAP_Y || my >= MAP_Y + MAP_H) return false;
        double step = Math.signum(wheel) * 20;
        if (tall > MAP_H) pan(panX, panY - step);
        else pan(panX - step, panY);
        return true;
    }
}
