package studio.boloto.vatracolonies.client;

import com.ldtteam.blockui.Loader;
import com.ldtteam.blockui.Pane;
import com.ldtteam.blockui.PaneBuilders;
import com.ldtteam.blockui.controls.ButtonImage;
import com.ldtteam.blockui.controls.ItemIcon;
import com.ldtteam.blockui.controls.Text;
import com.ldtteam.blockui.views.View;
import com.minecolonies.api.colony.IColonyView;
import com.minecolonies.core.client.gui.AbstractWindowSkeleton;
import com.minecolonies.core.colony.buildingextensions.FarmField;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import sereneseasons.api.season.Season;
import studio.boloto.vatracolonies.Network;
import studio.boloto.vatracolonies.SeasonPlan;
import studio.boloto.vatracolonies.SeasonalFarming;
import studio.boloto.vatracolonies.SeasonalField;
import studio.boloto.vatracolonies.VatraColonies;
import studio.boloto.vatracolonies.citybook.CityLayouts;

import java.util.Locale;
import java.util.function.Consumer;

/** The four season slots and the clearing toggle in the field menu. */
public final class SeasonSlots {
    private static final int BLACK = 0x000000;
    private static final int RED = 0xB00000;
    private static final int GREEN = 0x1E6B1E;

    private final AbstractWindowSkeleton window;
    private final View panel;
    private IColonyView colony;
    private FarmField field;
    /** What the panel currently shows, so tooltips are only rebuilt when something changed. */
    private String shown = "";

    public SeasonSlots(AbstractWindowSkeleton window, Consumer<Season> openSeedList) {
        this.window = window;
        Loader.createFromXMLFile(new ResourceLocation(VatraColonies.MOD_ID, CityLayouts.book(window) != null ? "gui/city/seasonslots.xml" : "gui/seasonslots.xml"), window);
        panel = window.findPaneOfTypeByID("vatra-seasons", View.class);
        for (Season season : Season.values()) {
            window.registerButton("vatra-seed-" + id(season), () -> openSeedList.accept(season));
            window.registerButton("vatra-rest-" + id(season), () -> setSeed(season, ItemStack.EMPTY));
        }
        window.registerButton("vatra-clear", this::toggleClearing);
    }

    public void update(@Nullable IColonyView colony, @Nullable FarmField field, int farmLevel, BlockPos pos) {
        this.colony = colony;
        this.field = field;
        boolean unlocked = colony != null && field != null && farmLevel >= SeasonalFarming.UNLOCK_LEVEL;
        panel.setVisible(unlocked);
        Pane locked = window.findPaneByID("vatra-locked");
        if (locked != null) locked.setVisible(colony != null && !unlocked);
        if (colony != null) {
            window.findPaneByID("select-seed").setVisible(!unlocked);
            window.findPaneByID("current-seed").setVisible(!unlocked);
        }
        if (unlocked) show(plan(), pos);
        else if (shown.isEmpty() && colony != null) {
            shown = "locked";
            tooltip(window.findPaneByID("select-seed"), text("locked", SeasonalFarming.UNLOCK_LEVEL));
        }
    }

    public void setSeed(Season season, ItemStack seed) {
        if (colony == null || field == null) return;
        SeasonPlan plan = plan();
        plan.setSeed(season, seed);
        ((SeasonalField) field).vatra$setPlan(plan);
        Network.sendToServer(new Network.SetSeasonSeed(colony.getID(), field.getPosition(), season, plan.seed(season)));
    }

    private void toggleClearing() {
        if (colony == null || field == null) return;
        SeasonPlan plan = plan();
        plan.setClearOutOfSeason(!plan.clearOutOfSeason());
        ((SeasonalField) field).vatra$setPlan(plan);
        Network.sendToServer(new Network.SetClearing(colony.getID(), field.getPosition(), plan.clearOutOfSeason()));
    }

    private SeasonPlan plan() {
        SeasonPlan plan = ((SeasonalField) field).vatra$getPlan();
        return plan != null ? plan : new SeasonPlan(field.getSeed());
    }

    private void show(SeasonPlan plan, BlockPos pos) {
        Season now = SeasonalFarming.currentSeason(Minecraft.getInstance().level);
        String state = now + plan.save().toString();
        if (state.equals(shown)) return;
        shown = state;

        for (Season season : Season.values()) {
            ItemStack seed = plan.seed(season);
            boolean grows = seed.isEmpty() || SeasonalFarming.growsIn(seed, season, Minecraft.getInstance().level, pos);
            Component name = Component.translatable("desc.sereneseasons." + id(season));

            ButtonImage button = window.findPaneOfTypeByID("vatra-seed-" + id(season), ButtonImage.class);
            Text title = window.findPaneOfTypeByID("vatra-name-" + id(season), Text.class);
            if (title != null) {
                // in the book the season and its crop are written out, and the button only picks
                title.setText(season == now ? Component.translatable("gui.vatracolonies.citybook.now", name) : name);
                title.setColors(season == now ? GREEN : BLACK);
                Text crop = window.findPaneOfTypeByID("vatra-crop-" + id(season), Text.class);
                crop.setText(seed.isEmpty() ? Component.translatable("gui.vatracolonies.citybook.rests") : grows ? seed.getHoverName()
                        : Component.translatable("gui.vatracolonies.citybook.slow", seed.getHoverName()));
                crop.setColors(grows ? 0x7A4F33 : RED);
                button.setText(Component.translatable("gui.vatracolonies.citybook.pick"));
            } else button.setText(season == now ? Component.literal("> ").append(name) : name);
            button.setColors(!grows ? RED : season == now ? GREEN : BLACK);
            tooltip(button, seed.isEmpty() ? text("rests", name)
                    : grows ? text("grows", seed.getHoverName(), name) : text("wrong_season", seed.getHoverName(), name));

            window.findPaneOfTypeByID("vatra-icon-" + id(season), ItemIcon.class).setItem(seed);
            Pane rest = window.findPaneByID("vatra-rest-" + id(season));
            rest.setVisible(!seed.isEmpty());
            tooltip(rest, text("rest_button", name));
        }

        ButtonImage clear = window.findPaneOfTypeByID("vatra-clear", ButtonImage.class);
        clear.setText(text(plan.clearOutOfSeason() ? "clear_on" : "clear_off"));
        tooltip(clear, text(plan.clearOutOfSeason() ? "clear_on.tooltip" : "clear_off.tooltip"));
    }

    private static void tooltip(Pane pane, Component text) {
        PaneBuilders.tooltipBuilder().hoverPane(pane).append(text).build();
    }

    private static Component text(String key, Object... args) {
        return Component.translatable("gui.vatracolonies.field." + key, args);
    }

    private static String id(Season season) {
        return season.name().toLowerCase(Locale.ROOT);
    }
}
