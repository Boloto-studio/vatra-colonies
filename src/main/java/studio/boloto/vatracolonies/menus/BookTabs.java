package studio.boloto.vatracolonies.menus;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;
import studio.boloto.vatracolonies.VatraColonies;
import studio.boloto.vatracolonies.hints.HintConfig;

/** Leather straps at the top of the inventory and of the books, to get from one to the next. They take the place of Custom NPCs' grey tabs. */
@Mod.EventBusSubscriber(modid = VatraColonies.MOD_ID, value = Dist.CLIENT)
public final class BookTabs {
    static final int WIDE = 28, TALL = 36, APART = 32;

    enum Tab {
        BAG("inventory", "key.inventory", Book.item(Items.BUNDLE)),
        JOURNAL("journal", "key.ftbquests.quests", Book.item(Items.WRITABLE_BOOK)),
        FACTIONS("factions", null, Book.picture("ic_shield")),
        SKILLS("skill_trees", "key.puffish_skills.open", Book.item(Items.EXPERIENCE_BOTTLE));

        private final String name;
        @Nullable
        private final String key;
        private final Book.Picture picture;

        Tab(String name, @Nullable String key, Book.Picture picture) {
            this.name = name;
            this.key = key;
            this.picture = picture;
        }

        Component text() {
            Component text = PauseMenu.text(name);
            return key == null ? text : OtherMods.withKey(text, key);
        }

        boolean there() {
            return switch (this) {
                case BAG -> true;
                case JOURNAL -> OtherMods.has("ftbquests") || OtherMods.has("customnpcs");
                case FACTIONS -> OtherMods.has("recruits") || OtherMods.has("customnpcs");
                case SKILLS -> OtherMods.has("puffish_skills");
            };
        }

        /** Whether something is waiting in there. */
        boolean waiting() {
            return switch (this) {
                case JOURNAL -> OtherMods.questRewards(Minecraft.getInstance().player) > 0;
                case SKILLS -> Paths.all().stream().anyMatch(path -> path.points() > 0);
                default -> false;
            };
        }

        void open(@Nullable Screen before) {
            Minecraft minecraft = Minecraft.getInstance();
            switch (this) {
                case BAG -> minecraft.setScreen(new InventoryScreen(minecraft.player));
                case JOURNAL -> {
                    if (MenusConfig.journal.get() && !ScreenSwap.isBroken(ScreenSwap.Kind.JOURNAL)) minecraft.setScreen(new Journal(before, false));
                    else OtherMods.quests();
                }
                case FACTIONS -> {
                    if (MenusConfig.factions.get() && !ScreenSwap.isBroken(ScreenSwap.Kind.FACTIONS)) minecraft.setScreen(new AllianceBook(before, -1));
                    else OtherMods.factions(minecraft.player);
                }
                case SKILLS -> {
                    if (MenusConfig.skills.get() && !ScreenSwap.isBroken(ScreenSwap.Kind.SKILLS)) minecraft.setScreen(new SkillBook(before, null));
                    else OtherMods.skills(null);
                }
            }
        }
    }

    private BookTabs() {}

    public static boolean on() {
        return HintConfig.SPEC.isLoaded() && MenusConfig.tabs.get();
    }

    /** The straps for a book. @param before where its Escape key leads, so that it still does after changing books */
    static List<Strap> of(int x, int y, Tab open, @Nullable Screen before) {
        List<Strap> straps = new ArrayList<>();
        for (Tab tab : Tab.values()) {
            if (!tab.there()) continue;
            Strap strap = new Strap(x + straps.size() * APART, y, tab, tab == open, () -> tab.open(before));
            strap.tip(tab.text());
            straps.add(strap);
        }
        return straps;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void inventory(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof InventoryScreen bag) || !on()) return;
        LocalPlayer player = Minecraft.getInstance().player;
        int at = 0;
        for (Tab tab : Tab.values()) {
            if (!tab.there()) continue;
            int from = 26 + at++ * APART;
            Strap strap = new Strap(0, 0, tab, tab == Tab.BAG, () -> {
                player.closeContainer(); // so that what lies in the crafting grid comes back
                tab.open(null);
            }) {
                @Override
                protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
                    place(bag, from); // the guide beside it moves the bag
                    super.renderWidget(g, mouseX, mouseY, partialTick);
                }
            };
            strap.place(bag, from);
            strap.setTooltip(Tooltip.create(tab.text()));
            event.addListener(strap);
        }
    }

    static class Strap extends Wood {
        private final Tab tab;
        private final boolean on, waiting;

        Strap(int x, int y, Tab tab, boolean on, Runnable action) {
            super(x, y, WIDE, TALL, tab.text(), action);
            this.tab = tab;
            this.on = on;
            this.waiting = !on && tab.waiting();
        }

@Override
        Boolean tab() {
            return on;
        }

        void place(InventoryScreen bag, int from) {
            setPosition(bag.getGuiLeft() + from, bag.getGuiTop() - TALL + 1);
        }

        @Override
        protected boolean lifts() {
            return false;
        }

        /** At once: the inventory doesn't tell buttons that the mouse was let go somewhere else. */
        @Override
        public void onClick(double mouseX, double mouseY) {
            if (!on) act();
        }

        @Override
        protected void draw(GuiGraphics g, int mouseX, int mouseY) {
            int skin = on ? 0xFF7D0D19 : lit() ? 0xFF7A4F33 : 0xFF683F23, light = on ? 0xFFB22520 : lit() ? 0xFF936946 : 0xFF7A4F33, dark = on ? 0xFF600016 : 0xFF45230F;
            for (int y = 0; y < TALL; y++) {
                int in = Math.max(0, Math.max(3 - y, y - (TALL - 4)));
                g.fill(in, y, WIDE - in, y + 1, Art.DARK);
                if (y == 0 || y == TALL - 1) continue;
                g.fill(in + 1, y, WIDE - in - 1, y + 1, y == 1 ? light : y == TALL - 2 ? dark : skin);
                if (y == 1 || y == TALL - 2) continue;
                g.fill(in + 1, y, in + 2, y + 1, light);
                g.fill(WIDE - in - 2, y, WIDE - in - 1, y + 1, dark);
            }
            for (int x = 4; x < WIDE - 4; x += 5) g.fill(x, 24, x + 3, 25, 0xFFD9A877);
            g.fill(11, 27, 17, 33, Art.DARK);
            g.fill(12, 28, 16, 32, 0xFFE0AC48);
            g.fill(12, 28, 16, 29, Art.PALE_GOLD);
            g.fill(12, 28, 13, 32, Art.PALE_GOLD);
            tab.picture.draw(g, 6, 5);
            if (!waiting) return;
            g.pose().pushPose();
            g.pose().translate(0, 0, 200);
            g.fill(20, 2, 26, 8, Art.DARK);
            g.fill(21, 3, 25, 7, Art.GOLD);
            g.pose().popPose();
        }
    }
}
