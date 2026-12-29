package studio.boloto.vatracolonies.menus;

import com.mojang.datafixers.util.Pair;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BannerItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BannerBlock;
import net.minecraft.world.level.block.entity.BannerBlockEntity;
import net.minecraft.world.level.block.entity.BannerPattern;
import net.minecraft.world.level.block.entity.BlockEntityType;
import org.jetbrains.annotations.Nullable;
import studio.boloto.vatracolonies.world.BannerSymbols;

/**
 * The two pages for starting an alliance or changing its name, banner and colours. A banner put together here is only a drawing for the
 * alliance: nobody gets an item, and none is needed.
 */
final class BannerMaker {
    /** How an alliance looks. {@code clothes} is a place in the soldiers mod's list of colours. */
    record Look(String name, CompoundTag banner, int map, int clothes) {}

    private static final int LEFT = 100, RIGHT = 332, TOP = 70, WIDE = 208, ACROSS = 8;
    private static final String[] LAYERS = {"stripes", "symbol", "edge"};
    private static final List<List<String>> PATTERNS = List.of(
            List.of("stripe_center", "stripe_middle", "stripe_left", "stripe_right", "stripe_top", "stripe_bottom", "stripe_downright", "stripe_downleft", "small_stripes", "straight_cross",
                    "cross", "half_vertical", "half_horizontal", "half_horizontal_bottom", "diagonal_left", "diagonal_right", "gradient", "gradient_up", "bricks"),
            symbols(),
            List.of("border", "curly_border", "triangles_top", "triangles_bottom", "triangle_top", "triangle_bottom", "square_top_left", "square_top_right", "square_bottom_left", "square_bottom_right"));
    private static final DyeColor[] DYES = {DyeColor.WHITE, DyeColor.LIGHT_GRAY, DyeColor.GRAY, DyeColor.BLACK, DyeColor.BROWN, DyeColor.RED, DyeColor.ORANGE, DyeColor.YELLOW,
            DyeColor.LIME, DyeColor.GREEN, DyeColor.CYAN, DyeColor.LIGHT_BLUE, DyeColor.BLUE, DyeColor.PURPLE, DyeColor.MAGENTA, DyeColor.PINK};
    private static final ChatFormatting[] MAP = {ChatFormatting.RED, ChatFormatting.DARK_RED, ChatFormatting.GOLD, ChatFormatting.YELLOW, ChatFormatting.GREEN, ChatFormatting.DARK_GREEN,
            ChatFormatting.AQUA, ChatFormatting.DARK_AQUA, ChatFormatting.BLUE, ChatFormatting.DARK_BLUE, ChatFormatting.LIGHT_PURPLE, ChatFormatting.DARK_PURPLE, ChatFormatting.WHITE,
            ChatFormatting.GRAY, ChatFormatting.DARK_GRAY, ChatFormatting.BLACK};
    /** The soldiers mod's colours, sorted; its bright pink, which stands for a mistake there, is left out. */
    private static final int[] CLOTHES = {0xFFFFFF, 0xD3D3D3, 0x808080, 0x404040, 0x000000, 0x337B9A, 0x335C9A, 0x15253E, 0x269C08, 0x008000, 0x0E3903, 0xB91515, 0x941010, 0x4A0808,
            0x8C4C18, 0x5E3B1D, 0x3F2713, 0x009696, 0x174444, 0x0B2222, 0xEDCA12, 0xDD9A19, 0xE56A11, 0x570265};
    private static final Random RANDOM = new Random();

    private final Player player;
    /** How it looks now, or null when it is a new one. */
    @Nullable
    final Look old;
    private final Runnable back;

    private String name = "";
    private DyeColor cloth = DyeColor.RED;
    /** Which pattern each layer has (empty for none), and its colour. */
    private final String[] patterns = {"", "", ""};
    private final DyeColor[] colors = {DyeColor.YELLOW, DyeColor.WHITE, DyeColor.YELLOW};
    /** A banner that didn't come from these pages; it stays until something is picked in here. */
    @Nullable
    private CompoundTag copied;
    private int map = ChatFormatting.RED.getId(), clothes = Alliances.clothes(0xB91515), tab, copies, sent;
    private boolean refused;

    private PaperBox box;
    private TextButton done;

    BannerMaker(Player player, @Nullable Look old, Runnable back) {
        this.player = player;
        this.old = old;
        this.back = back;
        if (old == null) return;
        name = old.name;
        map = old.map;
        clothes = old.clothes;
        take(old.banner);
    }

    private static List<String> symbols() {
        List<String> all = new ArrayList<>();
        for (String own : BannerSymbols.NAMES) all.add("vatracolonies:" + own);
        all.addAll(List.of("rhombus", "circle", "flower", "skull", "creeper", "globe", "piglin"));
        return all;
    }

    private static Component say(String key, Object... with) {
        return PauseMenu.text("banner." + key, with);
    }

    private static Component patternName(String id) {
        return say("p." + (id.isEmpty() ? "none" : id.substring(id.indexOf(':') + 1)));
    }

    // ---- the banner

    /** What is on a banner, from the cloth up. */
    private static List<Pair<Holder<BannerPattern>, DyeColor>> read(CompoundTag banner) {
        ItemStack stack = ItemStack.of(banner);
        return stack.getItem() instanceof BannerItem item ? BannerBlockEntity.createPatterns(item.getColor(), BannerBlockEntity.getItemPatterns(stack)) : List.of();
    }

    private static String id(Holder<BannerPattern> pattern) {
        ResourceLocation key = pattern.unwrapKey().orElseThrow().location();
        return key.getNamespace().equals("minecraft") ? key.getPath() : key.toString();
    }

    /** Starts from this banner. If it has more on it than fits in here, it stays as it is. */
    private void take(CompoundTag banner) {
        copied = banner;
        var parts = read(banner);
        if (parts.isEmpty()) return;
        String[] found = {"", "", ""};
        DyeColor[] with = colors.clone();
        int at = 0;
        for (var part : parts.subList(1, parts.size())) {
            String id = id(part.getFirst());
            while (at < 3 && !PATTERNS.get(at).contains(id)) at++;
            if (at == 3) return;
            found[at] = id;
            with[at++] = part.getSecond();
        }
        cloth = parts.get(0).getSecond();
        System.arraycopy(found, 0, patterns, 0, 3);
        System.arraycopy(with, 0, colors, 0, 3);
        copied = null;
    }

    private CompoundTag banner() {
        if (copied != null) return copied;
        var pattern = new BannerPattern.Builder();
        boolean any = false;
        for (int k = 0; k < 3; k++) {
            if (patterns[k].isEmpty()) continue;
            pattern.addPattern(BuiltInRegistries.BANNER_PATTERN.getHolderOrThrow(ResourceKey.create(Registries.BANNER_PATTERN, new ResourceLocation(patterns[k]))), colors[k]);
            any = true;
        }
        ItemStack stack = new ItemStack(BannerBlock.byColor(cloth));
        if (any) {
            CompoundTag data = new CompoundTag();
            data.put("Patterns", pattern.toListTag());
            BlockItem.setBlockEntityData(stack, BlockEntityType.BANNER, data);
        }
        return stack.save(new CompoundTag());
    }

    /** Whether two banners look the same. */
    static boolean same(CompoundTag one, CompoundTag other) {
        var a = read(one);
        var b = read(other);
        if (a.size() != b.size()) return false;
        for (int k = 0; k < a.size(); k++) if (a.get(k).getSecond() != b.get(k).getSecond() || !id(a.get(k).getFirst()).equals(id(b.get(k).getFirst()))) return false;
        return true;
    }

    /** Something is picked in here: from now on it counts, not a copied banner. */
    private void pick(Runnable what) {
        copied = null;
        what.run();
    }

    private void surprise() {
        List<DyeColor> left = new ArrayList<>(List.of(DYES));
        cloth = left.remove(RANDOM.nextInt(left.size()));
        for (int k = 0; k < 3; k++) {
            boolean on = k == 1 || RANDOM.nextFloat() < .55f;
            patterns[k] = on ? PATTERNS.get(k).get(RANDOM.nextInt(PATTERNS.get(k).size())) : "";
            colors[k] = k == 2 ? colors[1] : left.remove(RANDOM.nextInt(left.size()));
        }
    }

    /** The banners the player carries that have something on them. */
    private List<CompoundTag> carried() {
        List<CompoundTag> all = new ArrayList<>();
        for (int k = 0; k < player.getInventory().getContainerSize(); k++) {
            ItemStack stack = player.getInventory().getItem(k);
            if (!(stack.getItem() instanceof BannerItem)) continue;
            ListTag on = BannerBlockEntity.getItemPatterns(stack);
            if (on != null && !on.isEmpty()) all.add(stack.copyWithCount(1).save(new CompoundTag()));
        }
        return all;
    }

    private static void draw(GuiGraphics g, List<Pair<Holder<BannerPattern>, DyeColor>> parts, int x, int y, int w, int h) {
        g.fill(x - 1, y - 1, x + w + 1, y + h + 1, Art.DARK);
        for (var part : parts) {
            ResourceLocation file = BannerPattern.location(part.getFirst().unwrapKey().orElseThrow(), true).withPath(path -> "textures/" + path + ".png");
            float[] color = part.getSecond().getTextureDiffuseColors();
            g.flush();
            g.setColor(color[0], color[1], color[2], 1);
            Art.see();
            g.blit(file, x, y, w, h, 1, 1, 20, 40, 64, 64); // the front of the cloth in the game's own pictures
            g.setColor(1, 1, 1, 1);
        }
    }

    // ---- what it costs and what is wrong

    private int changes() {
        if (old == null) return 1;
        int count = name.strip().equals(old.name) ? 0 : 1;
        if (!same(banner(), old.banner)) count++;
        if (map != old.map) count++;
        if (clothes != old.clothes) count++;
        return count;
    }

    private int cost() {
        return changes() * Alliances.price();
    }

    /** Why it can't be done yet, or null. */
    @Nullable
    private Component wrong() {
        if (name.strip().length() < 3) return say("why.short");
        if (Alliances.nameTaken(name, old != null)) return say("why.taken");
        CompoundTag banner = banner();
        if (read(banner).size() < 2) return say("why.plain");
        if (Alliances.bannerTaken(banner, old != null)) return say("why.banner");
        if (changes() == 0) return say("why.same");
        int missing = cost() - Alliances.coins(player);
        return missing > 0 && !player.isCreative() ? say("why.coins", missing) : null;
    }

    private void done() {
        if (sent > 0 || wrong() != null) return;
        CompoundTag banner = banner();
        // the very same one, or everybody would hear about a new banner
        Look look = new Look(name.strip(), old != null && same(banner, old.banner) ? old.banner : banner, map, clothes);
        if (old == null) {
            Alliances.start(look);
            sent = 60; // the book turns the page when the new alliance arrives
            refused = false;
            check();
        } else {
            Alliances.change(look, cost());
            back.run();
        }
    }

    /** Every tick. */
    void tick() {
        box.tick();
        if (sent > 0 && --sent == 0) refused = true;
        check();
    }

    private void check() {
        Component wrong = wrong();
        done.active = wrong == null && sent == 0;
        done.tip(refused ? say("refused") : wrong);
        done.setMessage(say(old != null ? "save" : sent > 0 ? "starting" : "start"));
    }

    // ---- the pages

    void build(Consumer<AbstractWidget> add, Runnable again) {
        box = new PaperBox(LEFT, TOP + 28, WIDE, say("name"), name);
        box.setFilter(text -> text.codePoints().allMatch(c -> Character.isLetterOrDigit(c) || c == ' '));
        box.setResponder(text -> {
            name = text.replaceAll(" +", " ");
            refused = false;
        });
        add.accept(box);
        for (int k = 0; k < MAP.length; k++) {
            ChatFormatting color = MAP[k];
            add.accept(new Dot(LEFT + 98 + k % ACROSS * 13, TOP + 71 + k / ACROSS * 13, color.getColor(), map == color.getId(), say("map." + color.getName()), () -> {
                map = color.getId();
                again.run();
            }));
        }
        for (int k = 0; k < CLOTHES.length; k++) {
            int place = Alliances.clothes(CLOTHES[k]);
            if (place < 0) continue;
            add.accept(new Dot(LEFT + 98 + k % ACROSS * 13, TOP + 121 + k / ACROSS * 13, CLOTHES[k], clothes == place, null, () -> {
                clothes = place;
                again.run();
            }));
        }
        add.accept(new TextButton(LEFT, TOP + 224, 72, PauseMenu.text("factions.back"), back));
        add.accept(done = new TextButton(LEFT + 88, TOP + 224, 120, say("start"), this::done).red(true));

        int x = RIGHT;
        for (int k = 0; k < 4; k++) {
            int to = k;
            Tab each = new Tab(x, TOP + 26, say(k == 0 ? "cloth" : LAYERS[k - 1]), tab == k, () -> {
                tab = to;
                again.run();
            });
            add.accept(each);
            x += each.getWidth() + 10;
        }
        if (tab == 0) for (int k = 0; k < DYES.length; k++) {
            DyeColor color = DYES[k];
            var parts = new ArrayList<>(read(banner()));
            if (!parts.isEmpty()) parts.set(0, Pair.of(parts.get(0).getFirst(), color));
            add.accept(new Sample(k, Component.translatable("color.minecraft." + color.getName()), copied == null && cloth == color, parts, () -> {
                pick(() -> cloth = color);
                again.run();
            }));
        }
        else {
            int layer = tab - 1;
            List<String> all = PATTERNS.get(layer);
            for (int k = 0; k <= all.size(); k++) {
                String id = k == 0 ? "" : all.get(k - 1);
                var parts = id.isEmpty() ? null : new BannerPattern.Builder().addPattern(BuiltInRegistries.BANNER_PATTERN.getHolderOrThrow(
                        ResourceKey.create(Registries.BANNER_PATTERN, new ResourceLocation(id))), colors[layer]).toListTag();
                add.accept(new Sample(k, patternName(id), copied == null && patterns[layer].equals(id), parts == null ? null : BannerBlockEntity.createPatterns(cloth, parts), () -> {
                    pick(() -> patterns[layer] = id);
                    again.run();
                }));
            }
            for (int k = 0; k < DYES.length; k++) {
                DyeColor color = DYES[k];
                add.accept(new Dot(RIGHT + k * 13, TOP + 184, rgb(color), colors[layer] == color, Component.translatable("color.minecraft." + color.getName()), () -> {
                    pick(() -> colors[layer] = color);
                    again.run();
                }));
            }
        }
        add.accept(new TextButton(RIGHT, TOP + 224, 98, say("surprise"), () -> {
            pick(this::surprise);
            again.run();
        }).tip(say("surprise.tip")));
        List<CompoundTag> carried = carried();
        TextButton mine = new TextButton(RIGHT + 104, TOP + 224, 104, say("mine"), () -> {
            take(carried.get(copies++ % carried.size()));
            again.run();
        });
        mine.active = !carried.isEmpty();
        add.accept(mine.tip(say(carried.isEmpty() ? "mine.none" : "mine.tip")));
        check();
    }

    private static int rgb(DyeColor color) {
        float[] part = color.getTextureDiffuseColors();
        return Math.round(part[0] * 255) << 16 | Math.round(part[1] * 255) << 8 | Math.round(part[2] * 255);
    }

    void below(GuiGraphics g) {
        Book.title(g, say(old == null ? "title.new" : "title.edit").getString(), LEFT, TOP - 2, WIDE);
        Book.divider(g, LEFT, TOP + 18, 208);
        g.fill(LEFT + 3, TOP + 54, LEFT + 87, TOP + 62, Art.DARK);
        g.fill(LEFT + 4, TOP + 55, LEFT + 86, TOP + 61, 0xFF845937);
        g.fill(LEFT + 4, TOP + 55, LEFT + 86, TOP + 56, 0xFFAD8854);
        g.fill(LEFT + 4, TOP + 59, LEFT + 86, TOP + 61, 0xFF6D4327);
        for (int x : new int[]{LEFT + 1, LEFT + 85}) {
            g.fill(x - 1, TOP + 53, x + 5, TOP + 63, Art.DARK);
            g.fill(x, TOP + 54, x + 4, TOP + 62, 0xFFE0AC48);
        }
        draw(g, read(banner()), LEFT + 10, TOP + 62, 70, 140);
        Book.line(g, say("map"), LEFT + 98, TOP + 58, Book.RED);
        Book.line(g, say("clothes"), LEFT + 98, TOP + 108, Book.RED);
        String shown = Art.shorten(name.isBlank() ? say("your_name").getString() : name.strip(), 98);
        int w = Minecraft.getInstance().font.width(shown) + 11;
        g.fill(LEFT + 97, TOP + 175, LEFT + 99 + w, TOP + 191, 0xFF7A4F33);
        g.fill(LEFT + 98, TOP + 176, LEFT + 98 + w, TOP + 190, 0xFF1A0F08);
        ChatFormatting color = ChatFormatting.getById(map);
        Art.text(g, shown, LEFT + 104, TOP + 179, 0xFF000000 | (color == null || color.getColor() == null ? 0xFFFFFF : color.getColor()), 0);
        g.renderItem(Alliances.coin(), LEFT, TOP + 205);
        int changes = changes(), have = Alliances.coins(player);
        String coins = Alliances.coinName(say("gold").getString());
        Component text = old == null ? say("cost.new", cost(), coins, have) : changes == 0 ? say("cost.none", Alliances.price(), coins)
                : changes == 1 ? say("cost.one", cost(), coins, have) : say("cost.many", changes, cost(), coins, have);
        Book.line(g, text, LEFT + 20, TOP + 209, cost() > have && !player.isCreative() ? Book.RED : Book.INK);

        Book.title(g, say("banner").getString(), RIGHT, TOP - 2, WIDE);
        Book.divider(g, RIGHT, TOP + 18, 208);
        if (tab > 0) Book.line(g, say("its_colour"), RIGHT, TOP + 171, Book.RED);
    }

    /** A small square of colour. */
    private static final class Dot extends Wood {
        private final int color;
        private final boolean on;

        Dot(int x, int y, int color, boolean on, @Nullable Component name, Runnable action) {
            super(x, y, 12, 12, name == null ? Component.literal("#%06X".formatted(color)) : name, action);
            this.color = color;
            this.on = on;
            tip = name;
        }

        @Override
        protected boolean lifts() {
            return false;
        }

        @Override
        protected void draw(GuiGraphics g, int mouseX, int mouseY) {
            if (on || lit()) Book.frame(g, -1, -1, 14, 14, on ? 0xFF93171D : 0xFF936946);
            g.fill(0, 0, 12, 12, 0xFF280902);
            g.fill(1, 1, 11, 11, 0xFF000000 | color);
            if (on) {
                Book.frame(g, 1, 1, 10, 10, 0xFFFFE9A8);
                return;
            }
            g.fill(1, 1, 11, 2, 0x55FFFFFF);
            g.fill(1, 2, 2, 11, 0x55FFFFFF);
            g.fill(1, 10, 11, 11, 0x40000000);
            g.fill(10, 1, 11, 10, 0x40000000);
        }
    }

    /** A small banner to pick, or a line for none. */
    private static final class Sample extends Wood {
        @Nullable
        private final List<Pair<Holder<BannerPattern>, DyeColor>> parts;
        private final boolean on;

        Sample(int place, Component name, boolean on, @Nullable List<Pair<Holder<BannerPattern>, DyeColor>> parts, Runnable action) {
            super(RIGHT + place % ACROSS * 26, TOP + 43 + place / ACROSS * 40, 24, 36, name, action);
            this.on = on;
            this.parts = parts;
            tip = name;
        }

        @Override
        protected boolean lifts() {
            return false;
        }

        @Override
        protected void draw(GuiGraphics g, int mouseX, int mouseY) {
            g.fill(0, 0, 24, 36, on || lit() ? 0xFFFFF0D8 : 0xFFE8C5A4);
            Book.frame(g, 0, 0, 24, 36, on ? 0xFF93171D : lit() ? 0xFF936946 : 0xFFC79A78);
            if (on) Book.frame(g, 1, 1, 22, 34, 0xFF93171D);
            if (parts == null) g.fill(6, 17, 18, 19, 0xFFA97A58);
            else BannerMaker.draw(g, parts, 3, 3, 18, 30);
        }
    }

    /** One of the words above the samples. */
    private static final class Tab extends Wood {
        private final boolean on;

        Tab(int x, int y, Component name, boolean on, Runnable action) {
            super(x, y, Minecraft.getInstance().font.width(name) + 7, 14, name, action);
            this.on = on;
        }

        @Override
        protected boolean lifts() {
            return false;
        }

        @Override
        protected void draw(GuiGraphics g, int mouseX, int mouseY) {
            if (on) {
                g.fill(0, 0, width, 14, 0xFF280902);
                g.fill(1, 1, width - 1, 13, 0xFF7D0D19);
            }
            Art.text(g, getMessage().getString(), 4, 3, on ? 0xFFFFE9A8 : lit() ? 0xFF93171D : 0xFF7A4F33, 0);
        }
    }
}
