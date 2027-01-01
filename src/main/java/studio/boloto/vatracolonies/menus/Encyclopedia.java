package studio.boloto.vatracolonies.menus;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.logging.LogUtils;
import java.io.BufferedReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import studio.boloto.vatracolonies.VatraColonies;

/**
 * Everything worth looking up, in one book with a bookmark for each part. Creatures: the pages of Alex's Mobs' animal dictionary, read from that mod while
 * the game runs. Fighting: Epic Fight's moves, shown by the player's own character. A new part is a new {@link Part} with a list on the left and a page on the right.
 */
public final class Encyclopedia extends MenuScreen {
    private static final int LEFT = 100, RIGHT = 332, TOP = 52, WIDE = 206, ROW = 17, ROWS = 11, VIEW = 100;

    private enum Part {CREATURES, FIGHTING}

    private record Creature(ResourceLocation id, EntityType<?> type, String name, ResourceLocation text) {}

    private record Move(String name, List<String> keys, List<ResourceLocation> play) {}

    private record Kind(String id, ItemStack off, List<Move> moves) {}

    private record Weapon(String id, ItemStack icon, ItemStack hold, List<Kind> kinds) {}

    private static Part part = Part.CREATURES;
    @Nullable
    private static ResourceLocation chosen;
    private static String weapon = "", kind = "", move = "";

    private final List<Creature> creatures = new ArrayList<>();
    private final List<Weapon> weapons = new ArrayList<>();
    private final String held;
    private List<Creature> found = List.of();
    private String search = "";
    private int first, line;
    @Nullable
    private PaperBox box;
    private List<FormattedCharSequence> text = List.of();
    @Nullable
    private LivingEntity model;
    private float turn = 25;
    @Nullable
    private MoveFilm film;

    Encyclopedia(@Nullable Screen before) {
        super(ScreenSwap.Kind.ENCYCLOPEDIA, PauseMenu.text("encyclopedia"), before);
        if (OtherMods.has("alexsmobs")) readCreatures();
        if (OtherMods.has("epicfight")) readWeapons();
        held = OtherMods.has("epicfight") ? MoveFilm.inHand() : "";
        if (weapon.isEmpty()) weapon = held.isEmpty() ? "basics" : held;
        if (creatures.isEmpty()) part = Part.FIGHTING;
        find();
        if (chosen == null && !creatures.isEmpty()) chosen = creatures.get(0).id;
        read();
    }

    private static Component say(String key, Object... with) {
        return Component.translatable("vatracolonies.encyclopedia." + key, with);
    }

    // ---- creatures

    private void readCreatures() {
        ResourceManager files = Minecraft.getInstance().getResourceManager();
        for (Map.Entry<ResourceLocation, Resource> file : files.listResources("book/animal_dictionary", id -> id.getNamespace().equals("alexsmobs") && id.getPath().endsWith(".json")).entrySet()) {
            try (BufferedReader in = file.getValue().openAsReader()) {
                JsonObject page = JsonParser.parseReader(in).getAsJsonObject();
                if (!page.has("entity_renders") || page.getAsJsonArray("entity_renders").isEmpty() || !page.has("text")) continue;
                ResourceLocation id = new ResourceLocation(page.getAsJsonArray("entity_renders").get(0).getAsJsonObject().get("entity").getAsString());
                EntityType<?> type = ForgeRegistries.ENTITY_TYPES.containsKey(id) ? ForgeRegistries.ENTITY_TYPES.getValue(id) : null;
                if (type == null || creatures.stream().anyMatch(c -> c.id.equals(id))) continue;
                creatures.add(new Creature(id, type, page.has("title") ? I18n.get(page.get("title").getAsString()) : type.getDescription().getString(), new ResourceLocation("alexsmobs", page.get("text").getAsString())));
            } catch (IOException | RuntimeException e) {
                LogUtils.getLogger().warn("Could not read the page {}", file.getKey(), e);
            }
        }
        creatures.sort(Comparator.comparing(Creature::name));
    }

    /** The open creature's text, in the player's language if there is one, and its model. */
    private void read() {
        text = List.of();
        model = null;
        line = 0;
        Creature creature = creatures.stream().filter(c -> c.id.equals(chosen)).findFirst().orElse(null);
        if (creature == null) return;
        ResourceManager files = Minecraft.getInstance().getResourceManager();
        String path = "book/animal_dictionary/%s/" + creature.text.getPath();
        Resource file = files.getResource(new ResourceLocation("alexsmobs", path.formatted(Minecraft.getInstance().getLanguageManager().getSelected())))
                .or(() -> files.getResource(new ResourceLocation("alexsmobs", path.formatted("en_us")))).orElse(null);
        if (file != null) try (BufferedReader in = file.openAsReader()) {
            StringBuilder all = new StringBuilder();
            for (String s = in.readLine(); s != null; s = in.readLine()) all.append(s.strip()).append(' ');
            List<FormattedCharSequence> lines = new ArrayList<>();
            for (String words : all.toString().split("<NEWLINE>")) {
                if (words.isBlank()) continue;
                if (!lines.isEmpty()) lines.add(FormattedCharSequence.EMPTY);
                lines.addAll(Minecraft.getInstance().font.split(Component.literal(words.strip().replaceAll("\\s+", " ")), WIDE - 8));
            }
            text = lines;
        } catch (IOException e) {
            LogUtils.getLogger().warn("Could not read about {}", creature.id, e);
        }
        try {
            Entity made = creature.type.create(Minecraft.getInstance().level);
            if (made instanceof LivingEntity living) model = living;
        } catch (RuntimeException e) {
            LogUtils.getLogger().warn("Could not show {}", creature.id, e);
        }
    }

    private void find() {
        String look = search.toLowerCase(Locale.ROOT).strip();
        found = creatures.stream().filter(c -> c.name.toLowerCase(Locale.ROOT).contains(look)).toList();
        first = Math.max(0, Math.min(found.size() - ROWS, first));
    }

    // ---- fighting

    private void readWeapons() {
        try (BufferedReader in = Minecraft.getInstance().getResourceManager().openAsReader(new ResourceLocation(VatraColonies.MOD_ID, "encyclopedia/fighting.json"))) {
            for (JsonElement w : JsonParser.parseReader(in).getAsJsonArray()) {
                JsonObject weapon = w.getAsJsonObject();
                List<Kind> kinds = new ArrayList<>();
                for (JsonElement k : weapon.getAsJsonArray("kinds")) {
                    List<Move> moves = new ArrayList<>();
                    for (JsonElement m : k.getAsJsonObject().getAsJsonArray("moves")) {
                        JsonObject o = m.getAsJsonObject();
                        moves.add(new Move(o.get("name").getAsString(), list(o, "keys", s -> s), list(o, "play", ResourceLocation::new)));
                    }
                    kinds.add(new Kind(k.getAsJsonObject().get("id").getAsString(), stack(k.getAsJsonObject().get("off").getAsString()), moves));
                }
                weapons.add(new Weapon(weapon.get("id").getAsString(), stack(weapon.get("item").getAsString()), stack(weapon.get("hold").getAsString()), kinds));
            }
        } catch (IOException e) {
            LogUtils.getLogger().warn("Could not read the fighting moves", e);
        }
    }

    private static <T> List<T> list(JsonObject from, String key, Function<String, T> make) {
        List<T> all = new ArrayList<>();
        for (JsonElement e : from.getAsJsonArray(key)) all.add(make.apply(e.getAsString()));
        return all;
    }

    private static ItemStack stack(String id) {
        Item item = id.isEmpty() ? null : ForgeRegistries.ITEMS.getValue(new ResourceLocation(id));
        return item == null ? ItemStack.EMPTY : new ItemStack(item);
    }

    private Weapon weapon() {
        return weapons.stream().filter(w -> w.id.equals(weapon)).findFirst().orElse(weapons.get(0));
    }

    private Kind kind() {
        List<Kind> all = weapon().kinds;
        return all.stream().filter(k -> k.id.equals(kind)).findFirst().orElse(all.get(0));
    }

    private Move move() {
        List<Move> all = kind().moves;
        return all.stream().filter(m -> m.name.endsWith("." + move)).findFirst().orElse(all.get(0));
    }

    private void play() {
        film = new MoveFilm(weapon().hold, kind().off, move().play);
    }

    /** What the player really has to press. */
    private static String key(String key) {
        return switch (key) {
            case "Left click" -> bound("key.attack", "key.mouse.left", "left");
            case "Right click" -> bound("key.use", "key.mouse.right", "right");
            case "Hold left click" -> hold("key.epicfight.weapon_innate_skill", "key.mouse.left", "hold_left");
            case "Hold right click" -> hold("key.use", "key.mouse.right", "hold_right");
            case "Hold" -> hold("key.epicfight.weapon_innate_skill", "key.mouse.left", "hold_left");
            case "Left Ctrl" -> bound("key.sprint", "", "");
            case "Space" -> bound("key.jump", "", "");
            case "Left Alt" -> bound("key.epicfight.dodge", "", "");
            case "R" -> bound("key.epicfight.switch_mode", "", "");
            case "F" -> bound("key.epicfight.lock_on", "", "");
            case "direction" -> say("key.direction").getString();
            default -> key;
        };
    }

    private static String bound(String mapping, String usual, String word) {
        for (KeyMapping key : Minecraft.getInstance().options.keyMappings) {
            if (!key.getName().equals(mapping)) continue;
            if (studio.boloto.vatracolonies.deck.DeckGlyphs.on()) return key.getTranslatedKeyMessage().getString();
            return key.getKey().getName().equals(usual) ? say("key." + word).getString() : key.getTranslatedKeyMessage().getString();
        }
        return "?";
    }

    private static String hold(String mapping, String usual, String word) {
        String name = bound(mapping, usual, word);
        return name.equals(say("key." + word).getString()) ? name : say("key.hold", name).getString();
    }

    // ---- buttons

    @Override
    protected void build() {
        box = null;
        int k = 0;
        for (Part p : Part.values()) {
            if (p == Part.CREATURES ? creatures.isEmpty() : weapons.isEmpty()) continue;
            addRenderableWidget(new Book.Mark(52, 58 + 28 * k++, p == Part.CREATURES ? Book.picture("icon_beast") : Book.item(Items.IRON_SWORD), say(p.name().toLowerCase(Locale.ROOT)), p == part, () -> {
                part = p;
                rebuildWidgets();
            }));
        }
        addRenderableWidget(new Book.Close(541, 20, this::onClose));
        if (part == Part.CREATURES) {
            box = addRenderableWidget(new PaperBox(LEFT, TOP + 30, WIDE, say("search"), search));
            box.setResponder(words -> {
                if (words.equals(search)) return;
                search = words;
                first = 0;
                find();
                rebuildWidgets();
                setFocused(box);
            });
            for (int row = 0; row < Math.min(ROWS, found.size()); row++) {
                Creature creature = found.get(first + row);
                addRenderableWidget(new Book.Row(LEFT - 3, TOP + 50 + row * ROW, 206, ROW, Component.literal(creature.name), creature.id.equals(chosen), (g, w, h) -> {
                    Art.text(g, Art.shorten(creature.name, w - 12), 6, 5, Book.INK, 0);
                }, () -> {
                    chosen = creature.id;
                    turn = 25;
                    read();
                    rebuildWidgets();
                }));
            }
            film = null;
            return;
        }
        if (weapons.isEmpty()) return;
        for (int row = 0; row < weapons.size(); row++) {
            Weapon w = weapons.get(row);
            addRenderableWidget(new Book.Chapter(LEFT - 3, TOP + 22 + row * ROW, 214, ROW, (g, x, y) -> g.renderFakeItem(w.icon, x, y), say("weapon." + w.id), () -> w.id.equals(held) ? say("in_hand").getString() : "",
                    w == weapon(), () -> {
                weapon = w.id;
                move = "";
                rebuildWidgets();
            }));
        }
        List<Kind> kinds = weapon().kinds;
        int x = RIGHT + WIDE;
        if (kinds.size() > 1) for (int i = kinds.size() - 1; i >= 0; i--) {
            Kind it = kinds.get(i);
            Component name = say("kind." + weapon().id + "." + it.id);
            x -= font.width(name) + 6;
            addRenderableWidget(new PartyBook.Choice(x, TOP + 1, name, it == kind(), () -> {
                kind = it.id;
                rebuildWidgets();
            }));
            x -= 3;
        }
        List<Move> moves = kind().moves;
        for (int row = 0; row < moves.size(); row++) {
            Move it = moves.get(row);
            addRenderableWidget(new Book.Row(RIGHT - 3, TOP + 128 + row * ROW, 214, ROW, Component.translatable(it.name), it == move(), (g, w, h) -> {
                int left = keys(g, it.keys, w - 4, 2);
                Art.text(g, Art.shorten(Component.translatable(it.name).getString(), left - 10), 6, 5, Book.INK, 0);
                g.fill(0, h - 1, w, h, it == move() ? Book.RED : 0xFFE8C5A4);
            }, () -> {
                move = it.name.substring(it.name.lastIndexOf('.') + 1);
                rebuildWidgets();
            }));
        }
        play();
    }

    /** Draws keys next to each other, ending at a place. @return where they start */
    private int keys(GuiGraphics g, List<String> keys, int end, int y) {
        int x = end;
        for (int k = keys.size() - 1; k >= 0; k--) {
            String key = keys.get(k);
            boolean sign = key.equals("+") || key.matches("x\\d");
            String words = sign ? key : key(key);
            int w = font.width(words) + (sign ? 0 : 7);
            x -= w;
            if (!sign) {
                g.fill(x, y, x + w, y + 13, 0xFF936946);
                g.fill(x + 1, y + 1, x + w - 1, y + 12, 0xFFE8C5A4);
                g.fill(x + 1, y + 11, x + w - 1, y + 12, 0xFFC79A78);
            }
            Art.text(g, words, x + (sign ? 0 : 4), y + 3, sign ? Book.SOFT : Book.INK, 0);
            x -= 3;
        }
        return x;
    }

    @Override
    public void tick() {
        if (box != null) box.tick();
        if (model != null) model.tickCount++;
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
        Book.title(g, say(part.name().toLowerCase(Locale.ROOT)).getString(), LEFT, TOP - 2, WIDE);
        if (part == Part.CREATURES) creature(g);
        else if (!weapons.isEmpty()) fight(g);
    }

    /** The dark window things are shown in. */
    private static void window(GuiGraphics g, int y) {
        g.fill(RIGHT - 3, y - 4, RIGHT + WIDE + 3, y + VIEW + 4, Art.DARK);
        g.fill(RIGHT - 2, y - 3, RIGHT + WIDE + 2, y + VIEW + 3, 0xFF845937);
        g.fill(RIGHT, y - 1, RIGHT + WIDE, y + VIEW + 1, Art.DARK);
        g.fillGradient(RIGHT + 1, y, RIGHT + WIDE - 1, y + VIEW, 0xFF4A3323, 0xFF20120A);
    }

    private void creature(GuiGraphics g) {
        Book.divider(g, LEFT, TOP + 18, WIDE);
        if (found.isEmpty()) Art.text(g, say("none").getString(), LEFT, TOP + 58, Book.SOFT, 0);
        Book.scrolled(g, LEFT + 206, TOP + 50, ROWS * ROW, first, ROWS, found.size());
        Creature creature = creatures.stream().filter(c -> c.id.equals(chosen)).findFirst().orElse(null);
        if (creature == null) return;
        Book.title(g, creature.name, RIGHT, TOP - 2, WIDE);
        int y = TOP + 22;
        window(g, y);
        g.flush();
        if (model != null) {
            PoseStack.Pose start = g.pose().last();
            try {
                float tall = Math.max(.25f, model.getBbHeight()), across = Math.max(.25f, model.getBbWidth());
                int size = Math.max(6, Math.round(Math.min(62 / tall, 74 / across)));
                scissors(g, y);
                Art.shadow(g, RIGHT + WIDE / 2 - Math.round(across * size * .7f), y + 78, Math.round(across * size * 1.4f), 14);
                model.yBodyRot = model.yBodyRotO = model.yHeadRot = model.yHeadRotO = 180;
                model.setYRot(180);
                InventoryScreen.renderEntityInInventory(g, RIGHT + WIDE / 2, y + 86, size, new Quaternionf().rotateZ((float) Math.PI).rotateX(-.2f).rotateY(turn * (float) Math.PI / 180), null, model);
            } catch (RuntimeException | LinkageError e) { // some creatures can't be drawn outside a world
                while (g.pose().last() != start && !g.pose().clear()) g.pose().popPose();
                LogUtils.getLogger().warn("Could not draw {}", creature.id, e);
                model = null;
            } finally {
                g.disableScissor();
            }
        }
        int at = TOP + 134, shown = lines();
        for (int k = 0; k < Math.min(shown, text.size()); k++) Art.text(g, text.get(line + k), RIGHT, at + k * 10, Book.INK, 0);
        Book.scrolled(g, RIGHT + 206, at, shown * 10, line, shown, text.size());
    }

    private static int lines() {
        return 10;
    }

    private void scissors(GuiGraphics g, int y) {
        float k = fit.scale();
        g.enableScissor((int) Math.ceil(fit.x() + (RIGHT + 1) * k), (int) Math.ceil(fit.y() + y * k), (int) (fit.x() + (RIGHT + WIDE - 1) * k), (int) (fit.y() + (y + VIEW) * k));
    }

    private void fight(GuiGraphics g) {
        Book.title(g, say("weapon." + weapon().id).getString(), RIGHT, TOP - 2, 130);
        int y = TOP + 21;
        window(g, y);
        g.flush();
        if (film == null || film.empty()) Art.centered(g, say("nothing_to_show").getString(), RIGHT + WIDE / 2f, y + 46, Art.SAND, 0);
        else {
            float k = fit.scale();
            scissors(g, y);
            try {
                film.draw(g, fit.x() + RIGHT * k, fit.y() + y * k, WIDE * k, VIEW * k, turn, Motion.still());
            } finally {
                g.disableScissor();
            }
        }
        Book.words(g, font.split(Component.translatable(move().name + ".text"), WIDE), RIGHT, TOP + 133 + kind().moves.size() * ROW, Book.SOFT);
    }

    boolean onView(double x, double y) {
        double ux = fit.toX(x), uy = fit.toY(y);
        return ux >= RIGHT && ux < RIGHT + WIDE && uy >= TOP + 21 && uy < TOP + 23 + VIEW;
    }

    @Nullable
    @Override
    protected Component tipAt(int mouseX, int mouseY) {
        return null;
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double moveX, double moveY) {
        if (onView(x, y)) {
            turn += (float) (moveX / fit.scale()) * 1.6f;
            return true;
        }
        return super.mouseDragged(x, y, button, moveX, moveY);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double amount) {
        if (part != Part.CREATURES) return false;
        int by = -(int) Math.signum(amount);
        if (fit.toX(x) < 320) {
            first = Math.max(0, Math.min(found.size() - ROWS, first + by * 3));
            rebuildWidgets();
        } else line = Math.max(0, Math.min(text.size() - lines(), line + by * 2));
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
}
