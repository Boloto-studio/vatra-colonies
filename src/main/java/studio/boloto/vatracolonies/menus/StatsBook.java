package studio.boloto.vatracolonies.menus;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.achievement.StatsUpdateListener;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundClientCommandPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.stats.Stat;
import net.minecraft.stats.StatType;
import net.minecraft.stats.Stats;
import net.minecraft.stats.StatsCounter;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.ItemLike;
import net.minecraftforge.common.ForgeSpawnEggItem;
import org.jetbrains.annotations.Nullable;

/** What the player did in this world, as a book: the same numbers as Minecraft's own statistics, in plain words. */
public final class StatsBook extends MenuScreen implements StatsUpdateListener {
    private static final int LEFT = 100, RIGHT = 332, TOP = 52, WIDE = 206, ROW = 22, MOST = 7;

    private enum Page {GLANCE, TRAVEL, FIGHTS, CREATURES, THINGS, LIFE}

    private enum Tab {MINED, MADE, USED, FOUND, WORN}

    private record Entry(Book.Picture picture, String name, int count, int second) {}

    private record Way(String name, int far) {}

    /** What the game itself calls these is about "one cm" or opening a screen. */
    private static final Map<String, ItemLike> LIFE = Map.ofEntries(Map.entry("open_chest", Items.CHEST), Map.entry("interact_with_crafting_table", Items.CRAFTING_TABLE), Map.entry("open_barrel", Items.BARREL),
            Map.entry("sleep_in_bed", Items.RED_BED), Map.entry("interact_with_furnace", Items.FURNACE), Map.entry("eat_cake_slice", Items.CAKE), Map.entry("talked_to_villager", Items.EMERALD),
            Map.entry("traded_with_villager", Items.GOLD_NUGGET), Map.entry("fish_caught", Items.COD), Map.entry("animals_bred", Items.WHEAT), Map.entry("enchant_item", Items.ENCHANTED_BOOK),
            Map.entry("open_enderchest", Items.ENDER_CHEST), Map.entry("open_shulker_box", Items.SHULKER_BOX), Map.entry("interact_with_anvil", Items.ANVIL), Map.entry("interact_with_campfire", Items.CAMPFIRE),
            Map.entry("interact_with_brewingstand", Items.BREWING_STAND), Map.entry("interact_with_stonecutter", Items.STONECUTTER), Map.entry("interact_with_blast_furnace", Items.BLAST_FURNACE),
            Map.entry("interact_with_smoker", Items.SMOKER), Map.entry("interact_with_smithing_table", Items.SMITHING_TABLE), Map.entry("interact_with_loom", Items.LOOM), Map.entry("play_record", Items.MUSIC_DISC_CAT),
            Map.entry("play_noteblock", Items.NOTE_BLOCK), Map.entry("bell_ring", Items.BELL), Map.entry("raid_win", Items.TOTEM_OF_UNDYING), Map.entry("pot_flower", Items.FLOWER_POT),
            Map.entry("waystone_activated", Items.ENDER_PEARL), Map.entry("drop", Items.DROPPER));

    private static Page page = Page.GLANCE;
    private static Tab tab = Tab.MINED;

    private final StatsCounter stats;
    private boolean here;
    private String search = "";
    private int first;
    @Nullable
    private PaperBox box;
    private List<Entry> rows = List.of(), creatures = List.of(), life = List.of();
    private List<Way> ways = List.of();
    private int things;

    StatsBook(@Nullable Screen before) {
        super(ScreenSwap.Kind.STATS, PauseMenu.text("stats"), before);
        stats = net.minecraft.client.Minecraft.getInstance().player.getStats();
        gather();
        net.minecraft.client.Minecraft.getInstance().getConnection().send(new ServerboundClientCommandPacket(ServerboundClientCommandPacket.Action.REQUEST_STATS));
    }

    private static Component say(String key, Object... with) {
        return PauseMenu.text("stats." + key, with);
    }

    private static String word(String key, Object... with) {
        return say(key, with).getString();
    }

    // ---- numbers

    /** The server's answer. */
    @Override
    public void onStatsUpdated() {
        here = true;
        gather();
        rebuildWidgets();
    }

    private void gather() {
        creatures = new ArrayList<>();
        for (EntityType<?> type : net.minecraftforge.registries.ForgeRegistries.ENTITY_TYPES) {
            int beaten = of(Stats.ENTITY_KILLED, type), beat = of(Stats.ENTITY_KILLED_BY, type);
            if (beaten + beat > 0) creatures.add(new Entry(icon(type), type.getDescription().getString(), beaten, beat));
        }
        creatures.sort(Comparator.comparingInt((Entry e) -> -e.count).thenComparingInt(e -> -e.second).thenComparing(Entry::name));
        things = 0;
        for (Item item : net.minecraftforge.registries.ForgeRegistries.ITEMS) {
            boolean known = false;
            for (Tab t : Tab.values()) known |= count(t, item) > 0;
            if (known) things++;
        }
        ways = new ArrayList<>();
        life = new ArrayList<>();
        for (Stat<ResourceLocation> stat : Stats.CUSTOM) {
            int value = stats.getValue(stat);
            if (value <= 0) continue;
            ResourceLocation id = stat.getValue();
            String path = id.getPath();
            if (path.endsWith("_one_cm")) ways.add(new Way(way(id), value));
            else if (LIFE.containsKey(path)) life.add(new Entry(Book.item(LIFE.get(path)), word("life." + path), value, 0));
        }
        ways.removeIf(way -> way.far < 5000);
        ways.sort(Comparator.comparingInt(way -> -way.far));
        life.sort(Comparator.comparingInt((Entry e) -> -e.count));
        find();
    }

    private static String way(ResourceLocation id) {
        String ours = "vatracolonies.menus.stats.way." + id.getPath().replace("_one_cm", "");
        return I18n.exists(ours) ? I18n.get(ours) : I18n.get("stat." + id.getNamespace() + "." + id.getPath());
    }

    private <T> int of(StatType<T> type, T what) {
        return type.contains(what) ? stats.getValue(type, what) : 0;
    }

    private int own(ResourceLocation id) {
        return stats.getValue(Stats.CUSTOM.get(id));
    }

    private int count(Tab from, Item item) {
        return switch (from) {
            case MINED -> item instanceof net.minecraft.world.item.BlockItem block && block.getBlock().asItem() == item ? of(Stats.BLOCK_MINED, block.getBlock()) : 0;
            case MADE -> of(Stats.ITEM_CRAFTED, item);
            case USED -> of(Stats.ITEM_USED, item);
            case FOUND -> of(Stats.ITEM_PICKED_UP, item);
            case WORN -> of(Stats.ITEM_BROKEN, item);
        };
    }

    private List<Entry> items(Tab from) {
        List<Entry> all = new ArrayList<>();
        for (Item item : net.minecraftforge.registries.ForgeRegistries.ITEMS) {
            int count = count(from, item);
            if (count > 0) all.add(new Entry(Book.item(item), new ItemStack(item).getHoverName().getString(), count, 0));
        }
        all.sort(Comparator.comparingInt((Entry e) -> -e.count).thenComparing(Entry::name));
        return all;
    }

    /** The rows of the open page. */
    private void find() {
        String look = search.toLowerCase(Locale.ROOT).strip();
        Predicate<Entry> fits = entry -> entry.name.toLowerCase(Locale.ROOT).contains(look);
        rows = switch (page) {
            case CREATURES -> creatures.stream().filter(fits).toList();
            case THINGS -> items(tab).stream().filter(fits).toList();
            case LIFE -> life;
            default -> List.of();
        };
        move(0);
    }

    private void move(int by) {
        first = Math.max(0, Math.min(rows.size() - shown(), first + by));
    }

    private static int shown() {
        return page == Page.LIFE ? 8 : MOST;
    }

    private static Book.Picture icon(EntityType<?> type) {
        if (type == EntityType.SPIDER || type == EntityType.CAVE_SPIDER) return Book.item(Items.SPIDER_EYE);
        if (type == EntityType.ZOMBIE) return Book.item(Items.ROTTEN_FLESH);
        if (type == EntityType.SKELETON) return Book.item(Items.BONE);
        if (type == EntityType.CREEPER) return Book.item(Items.GUNPOWDER);
        if (type == EntityType.PLAYER) return Book.item(Items.PLAYER_HEAD);
        SpawnEggItem egg = ForgeSpawnEggItem.fromEntityType(type);
        return Book.item(egg == null ? Items.IRON_SWORD : egg);
    }

    static String number(long n) {
        return String.format(Locale.ROOT, "%,d", n).replace(',', ' ');
    }

    private static String time(int ticks) {
        int minutes = ticks / 1200;
        return minutes < 60 ? word("minutes", minutes) : word("hours", number(minutes / 60), minutes % 60);
    }

    private static String far(long cm, boolean exact) {
        double km = cm / 100000d;
        return word("km", exact && km < 1000 ? String.format(Locale.ROOT, "%.1f", km) : number((long) km));
    }

    private static String hearts(int tenths) {
        int hearts = Math.round(tenths / 20f);
        return hearts == 1 ? word("heart") : word("hearts", number(hearts));
    }

    private long travelled() {
        return ways.stream().mapToLong(Way::far).sum();
    }

    // ---- buttons

    @Override
    protected void build() {
        box = null;
        Book.Picture[] pictures = {Book.item(Items.CLOCK), Book.item(Items.IRON_BOOTS), Book.item(Items.IRON_SWORD), Book.item(Items.BONE), Book.item(Items.STONE), Book.item(Items.RED_BED)};
        for (Page p : Page.values()) {
            addRenderableWidget(new Book.Chapter(LEFT - 3, TOP + 60 + p.ordinal() * 22, 214, 21, pictures[p.ordinal()], say(p.name().toLowerCase(Locale.ROOT)), () -> switch (p) {
                case TRAVEL -> far(travelled(), false);
                case FIGHTS -> number(own(Stats.MOB_KILLS));
                case CREATURES -> number(creatures.size());
                case THINGS -> number(things);
                default -> "";
            }, p == page, () -> open(p)));
        }
        addRenderableWidget(new Book.Close(541, 20, this::onClose));
        if (page == Page.THINGS) {
            int x = RIGHT - 3;
            for (Tab t : Tab.values()) {
                Component name = say("tab." + t.name().toLowerCase(Locale.ROOT));
                addRenderableWidget(new PartyBook.Choice(x, TOP + 31, name, t == tab, () -> {
                    tab = t;
                    fresh();
                }));
                x += font.width(name) + 8;
            }
        }
        if (page == Page.THINGS || page == Page.CREATURES) {
            box = addRenderableWidget(new PaperBox(RIGHT, TOP + (page == Page.THINGS ? 50 : 32), WIDE, say("search"), search));
            box.setResponder(text -> {
                if (text.equals(search)) return;
                search = text;
                first = 0;
                find();
            });
        }
    }

    private void open(Page p) {
        page = p;
        search = "";
        fresh();
    }

    private void fresh() {
        first = 0;
        find();
        rebuildWidgets();
    }

    @Override
    public void tick() {
        if (box != null) box.tick();
    }

    // ---- drawing

    @Override
    protected void behind(GuiGraphics g) {
        g.fill(0, 0, width, height, 0xA8140A05);
    }

    @Override
    protected void below(GuiGraphics g, int mouseX, int mouseY) {
        Book.open(g, 74, 28, 492, 294, 320);
        g.flush();
        PartyBook.face(g, minecraft.player.getUUID(), LEFT + 4, TOP + 4, 32);
        Art.text(g, minecraft.player.getGameProfile().getName(), LEFT + 46, TOP + 4, Book.RED, 0);
        soft(g, word("here", time(own(Stats.PLAY_TIME))), LEFT + 46, TOP + 16);
        soft(g, word("day", number(minecraft.level.getDayTime() / 24000 + 1)), LEFT + 46, TOP + 27);
        Book.divider(g, LEFT, TOP + 46, WIDE);
        soft(g, word("yours"), LEFT, TOP + 226);
        Book.title(g, word(page.name().toLowerCase(Locale.ROOT)), RIGHT, TOP - 2, WIDE);
        Book.divider(g, RIGHT, TOP + 18, WIDE);
        switch (page) {
            case GLANCE -> glance(g);
            case TRAVEL -> travel(g);
            case FIGHTS -> fights(g);
            case CREATURES -> {
                Book.right(g, word("beaten"), RIGHT + 138, TOP + 54, Book.SOFT);
                Book.right(g, word("beat_you"), RIGHT + 202, TOP + 54, Book.SOFT);
                list(g, TOP + 66);
                soft(g, word("hidden"), RIGHT, TOP + 226);
            }
            case THINGS -> list(g, TOP + 71);
            case LIFE -> list(g, TOP + 32);
        }
    }

    private static void soft(GuiGraphics g, String text, int x, int y) {
        Art.text(g, text, x, y, Book.SOFT, 0);
    }

    private static void fact(GuiGraphics g, String name, String value, int x, int y) {
        soft(g, name, x, y);
        Art.text(g, value, x, y + 12, Book.RED, 0);
    }

    private void glance(GuiGraphics g) {
        fact(g, word("time"), time(own(Stats.PLAY_TIME)), RIGHT, TOP + 34);
        fact(g, word("nights"), number(own(Stats.SLEEP_IN_BED)), RIGHT + 116, TOP + 34);
        fact(g, word("alive"), time(own(Stats.TIME_SINCE_DEATH)), RIGHT, TOP + 64);
        fact(g, word("deaths"), number(own(Stats.DEATHS)), RIGHT + 116, TOP + 64);
        Book.divider(g, RIGHT, TOP + 92, WIDE);
        card(g, 0, 108, "most.mined", items(Tab.MINED).stream().findFirst().orElse(null), false);
        card(g, 105, 108, "most.made", items(Tab.MADE).stream().findFirst().orElse(null), false);
        card(g, 0, 160, "most.beaten", creatures.stream().filter(e -> e.count > 0).findFirst().orElse(null), false);
        card(g, 105, 160, "most.deadly", creatures.stream().filter(e -> e.second > 0).max(Comparator.comparingInt(Entry::second)).orElse(null), true);
        soft(g, word("worlds"), RIGHT, TOP + 216);
    }

    private void card(GuiGraphics g, int x, int y, String name, @Nullable Entry entry, boolean deaths) {
        x += RIGHT;
        y += TOP;
        g.fill(x, y, x + 101, y + 46, 0xFFE8C5A4);
        Book.frame(g, x, y, 101, 46, 0xFFC79A78);
        soft(g, word(name), x + 6, y + 5);
        if (entry == null) {
            soft(g, word("nothing"), x + 6, y + 24);
            return;
        }
        entry.picture.draw(g, x + 6, y + 21);
        Art.text(g, Art.shorten(entry.name, 71), x + 27, y + 18, Book.INK, 0);
        Art.text(g, !deaths ? number(entry.count) : entry.second == 1 ? word("once") : word("times", entry.second), x + 27, y + 30, Book.RED, 0);
    }

    private void travel(GuiGraphics g) {
        String all = far(travelled(), true);
        Art.text(g, all, RIGHT, TOP + 32, Book.RED, 0);
        soft(g, word("in_all"), RIGHT + font.width(all) + 6, TOP + 32);
        for (int k = 0; k < Math.min(7, ways.size()); k++) {
            Way way = ways.get(k);
            int y = TOP + 52 + k * 22;
            Art.text(g, Art.shorten(way.name, 84), RIGHT, y, Book.INK, 0);
            Book.bar(g, RIGHT + 89, y + 1, 70, Math.max(.02f, (float) way.far / ways.get(0).far), 0xFF4C6C52);
            Book.right(g, far(way.far, true), RIGHT + WIDE, y, Book.SOFT);
        }
        soft(g, word("jumped", number(own(Stats.JUMP))), RIGHT, TOP + 212);
    }

    private void fights(GuiGraphics g) {
        fact(g, word("beaten"), number(own(Stats.MOB_KILLS)), RIGHT, TOP + 34);
        fact(g, word("deaths"), number(own(Stats.DEATHS)), RIGHT + 74, TOP + 34);
        fact(g, word("blocked"), hearts(own(Stats.DAMAGE_BLOCKED_BY_SHIELD)), RIGHT + 134, TOP + 34);
        Book.divider(g, RIGHT, TOP + 62, WIDE);
        int dealt = own(Stats.DAMAGE_DEALT), taken = own(Stats.DAMAGE_TAKEN);
        float most = Math.max(1, Math.max(dealt, taken));
        Art.text(g, word("dealt"), RIGHT, TOP + 78, Book.INK, 0);
        Book.bar(g, RIGHT + 1, TOP + 92, WIDE - 2, dealt / most, 0xFF4C6C52);
        soft(g, hearts(dealt), RIGHT, TOP + 104);
        Art.text(g, word("taken"), RIGHT, TOP + 122, Book.INK, 0);
        Book.bar(g, RIGHT + 1, TOP + 136, WIDE - 2, taken / most, 0xFF93171D);
        soft(g, hearts(taken), RIGHT, TOP + 148);
        Book.divider(g, RIGHT, TOP + 166, WIDE);
        Art.text(g, word("who"), RIGHT, TOP + 180, Book.RED, 0);
        List<Entry> foes = creatures.stream().filter(e -> e.second > 0).sorted(Comparator.comparingInt(e -> -e.second)).limit(3).toList();
        if (foes.isEmpty()) soft(g, word("nobody"), RIGHT, TOP + 194);
        for (int k = 0; k < foes.size(); k++) {
            Art.text(g, Art.shorten(foes.get(k).name, 160), RIGHT, TOP + 194 + k * 13, Book.INK, 0);
            Book.right(g, number(foes.get(k).second), RIGHT + WIDE, TOP + 194 + k * 13, Book.SOFT);
        }
    }

    private void list(GuiGraphics g, int y) {
        int end = page == Page.CREATURES ? 138 : 196;
        if (rows.isEmpty()) soft(g, word(!here ? "wait" : search.isBlank() ? "nothing" : "not_found"), RIGHT, y + 6);
        for (int k = 0; k < Math.min(shown(), rows.size()); k++) {
            Entry entry = rows.get(first + k);
            int at = y + k * ROW;
            entry.picture.draw(g, RIGHT, at + 2);
            String count = number(entry.count);
            Art.text(g, Art.shorten(entry.name, end - 30 - font.width(count)), RIGHT + 22, at + 6, Book.INK, 0);
            if (page != Page.CREATURES) Book.right(g, count, RIGHT + end, at + 6, Book.RED);
            else {
                if (entry.count > 0) Book.right(g, count, RIGHT + end, at + 6, Book.SOFT);
                if (entry.second > 0) Book.right(g, number(entry.second), RIGHT + 196, at + 6, Book.RED);
            }
            g.fill(RIGHT - 3, at + ROW - 2, RIGHT + 203, at + ROW - 1, 0xFFE8C5A4);
        }
        Book.scrolled(g, RIGHT + 206, y, shown() * ROW, first, shown(), rows.size());
    }

    @Override
    public boolean mouseScrolled(double x, double y, double amount) {
        if (fit.toX(x) < 320) return false;
        move(-(int) Math.signum(amount) * 2);
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (!(getFocused() instanceof PaperBox) && minecraft.options.keyInventory.matches(key, scan)) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    /** The world must run until the numbers are here. */
    @Override
    public boolean isPauseScreen() {
        return here;
    }
}
