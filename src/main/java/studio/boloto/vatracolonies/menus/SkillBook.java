package studio.boloto.vatracolonies.menus;

import com.mojang.math.Axis;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import net.puffish.skillsmod.api.Skill;
import net.puffish.skillsmod.client.SkillsClientMod;
import net.puffish.skillsmod.client.config.ClientFrameConfig;
import net.puffish.skillsmod.client.config.ClientIconConfig;
import net.puffish.skillsmod.client.config.skill.ClientSkillConfig;
import net.puffish.skillsmod.client.config.skill.ClientSkillConnectionConfig;
import net.puffish.skillsmod.client.config.skill.ClientSkillDefinitionConfig;
import net.puffish.skillsmod.client.data.ClientCategoryData;
import net.puffish.skillsmod.client.gui.SkillsScreen;
import net.puffish.skillsmod.client.network.packets.out.SkillClickOutPacket;
import org.jetbrains.annotations.Nullable;

/** The five paths' trees in one book, in place of the screen of Pufferfish's Skills. Only loaded when that mod is there. */
public final class SkillBook extends MenuScreen implements studio.boloto.vatracolonies.deck.PadSpots {
    /** The texts of a skill, taken out of its description. */
    private record Words(String name, String ukrainian, @Nullable Component school, Component text) {}

    private static final class Node {
        final ClientSkillConfig skill;
        final ClientSkillDefinitionConfig what;
        final String kind;
        final int x, y, size;

        Node(ClientSkillConfig skill, ClientSkillDefinitionConfig what, int x, int y) {
            this.skill = skill;
            this.what = what;
            this.kind = what.frame() instanceof ClientFrameConfig.AdvancementFrameConfig frame ? frame.frame().getName() : "task";
            this.x = x;
            this.y = y;
            this.size = Book.size(kind);
        }
    }

    private static final int LEFT = 54, RIGHT = 456, TOP = 55, WIDE = 150, MAP_X = 51, MAP_Y = 73, MAP_W = 384, MAP_H = 250;
    /** How many ways to earn points each path's page lists. */
    private static final Map<String, Integer> WAYS = Map.of("hutsul", 5, "kozak", 1, "plastun", 4, "molfar", 4, "maister", 4);
    /** Where each tree was left. */
    private static final Map<ResourceLocation, float[]> PLACES = new HashMap<>();
    @Nullable
    private static ResourceLocation last;

    private List<Paths.Path> paths = List.of();
    @Nullable
    private ClientCategoryData tree;
    private final Map<String, Node> nodes = new LinkedHashMap<>();
    private int minX, maxX, minY, maxY;
    private String picked = "", known = "";
    private boolean asking, held, moved;

    SkillBook(@Nullable Screen before, @Nullable ResourceLocation open) {
        super(ScreenSwap.Kind.SKILLS, PauseMenu.text("skill_trees"), before instanceof SkillBook book ? book.before : before);
        if (open != null) last = open;
    }

    static SkillBook inPlaceOf(Screen usual, @Nullable Screen before) {
        Optional<?> open = ObfuscationReflectionHelper.getPrivateValue(SkillsScreen.class, (SkillsScreen) usual, "optActiveCategoryId");
        return new SkillBook(before, open == null ? null : (ResourceLocation) open.orElse(null));
    }

    private static Component say(String key, Object... with) {
        return PauseMenu.text("skills." + key, with);
    }

    // ---- the tree

    private void read() {
        paths = Paths.all();
        Map<?, ?> trees = ObfuscationReflectionHelper.getPrivateValue(SkillsClientMod.class, SkillsClientMod.getInstance(), "categories");
        tree = trees == null || last == null ? null : (ClientCategoryData) trees.get(last);
        if (tree == null && !paths.isEmpty()) {
            last = paths.get(0).id();
            tree = (ClientCategoryData) trees.get(last);
        }
        nodes.clear();
        if (tree == null) return;
        Collection<?> skills = tree.getConfig().skills().values();
        boolean small = skills.size() < 40; // then the whole tree fits, a little squeezed
        minX = minY = Integer.MAX_VALUE;
        maxX = maxY = Integer.MIN_VALUE;
        for (Object each : skills) {
            ClientSkillConfig skill = (ClientSkillConfig) each;
            Optional<?> what = tree.getConfig().getDefinitionById(skill.definitionId());
            if (what.isEmpty()) continue;
            Node node = new Node(skill, (ClientSkillDefinitionConfig) what.get(), skill.x(), small ? Math.round((skill.y() + 112) * .81f) - 112 : skill.y());
            nodes.put(skill.id(), node);
            minX = Math.min(minX, node.x);
            maxX = Math.max(maxX, node.x);
            minY = Math.min(minY, node.y);
            maxY = Math.max(maxY, node.y);
        }
        PLACES.computeIfAbsent(last, id -> {
            Node root = nodes.values().stream().filter(node -> node.skill.isRoot()).findFirst().orElse(null);
            return new float[] {MAP_W / 2f, small ? 20 - minY : MAP_H / 2f - (root == null ? 0 : root.y)};
        });
        known = signature();
    }

    private String signature() {
        if (tree == null) return "";
        StringBuilder all = new StringBuilder().append(tree.getPointsLeft());
        for (Node node : nodes.values()) all.append(state(node).ordinal());
        for (Paths.Path path : Paths.all()) all.append(' ').append(path.points());
        return all.toString();
    }

    private Skill.State state(Node node) {
        Skill.State state = tree.getSkillState(node.skill);
        return state == null ? Skill.State.LOCKED : state;
    }

    /** @return done, now or no, as the frames are called */
    private String look(Node node) {
        return switch (state(node)) {
            case UNLOCKED -> "done";
            case AVAILABLE, AFFORDABLE -> "now";
            default -> "no";
        };
    }

    /** Skills are learned on the server, and points come in while the book is open. */
    @Override
    public void tick() {
        Map<?, ?> trees = ObfuscationReflectionHelper.getPrivateValue(SkillsClientMod.class, SkillsClientMod.getInstance(), "categories");
        if (trees != null && last != null && trees.get(last) != tree || !known.equals(signature())) rebuildWidgets();
    }

    private static Words words(ClientSkillDefinitionConfig skill) {
        Component whole = skill.description(), school = null, text = null;
        String ukrainian = "";
        List<Component> parts = new java.util.ArrayList<>(whole.getSiblings());
        parts.add(0, net.minecraft.network.chat.MutableComponent.create(whole.getContents()).setStyle(whole.getStyle()));
        for (Component part : parts) {
            if (!(part.getContents() instanceof TranslatableContents key)) continue;
            if (key.getKey().endsWith(".uk")) ukrainian = part.getString();
            else if (key.getKey().endsWith(".text")) text = part;
            else if (key.getKey().startsWith("vatra.school.")) school = part;
        }
        return new Words(skill.title().getString(), ukrainian, school, text == null ? whole : text);
    }

    // ---- buttons

    @Override
    protected void build() {
        read();
        for (int k = 0; k < paths.size(); k++) {
            Paths.Path path = paths.get(k);
            var icon = PauseMenu.PathIcons.of(path.id());
            addRenderableWidget(new Book.Mark(4, 60 + k * 28, (g, x, y) -> g.renderFakeItem(icon, x, y), path.name(), path.id().equals(last), () -> {
                last = path.id();
                pick("");
            }));
        }
        BookTabs.of(50, 5, BookTabs.Tab.SKILLS, before).forEach(this::addRenderableWidget);
        Node open = nodes.get(picked);
        if (open == null) return;
        addRenderableWidget(new Question(LEFT + 92, TOP, () -> pick("")));
        if (state(open) != Skill.State.AFFORDABLE) return;
        if (!asking) {
            addRenderableWidget(new TextButton(RIGHT + 15, TOP + 240, 120, say("learn"), () -> {
                asking = true;
                rebuildWidgets();
            }).red(true));
            return;
        }
        // the first of the two is where "Learn" wasn't, so that a double click doesn't answer
        addRenderableWidget(new TextButton(RIGHT + 78, TOP + 212, 72, say("yes"), () -> {
            asking = false;
            SkillsClientMod.getInstance().getPacketSender().send(new SkillClickOutPacket(last, open.skill.id()));
            rebuildWidgets();
        }).red(true));
        addRenderableWidget(new TextButton(RIGHT, TOP + 212, 72, say("no"), () -> {
            asking = false;
            rebuildWidgets();
        }));
    }

    private void pick(String id) {
        picked = id;
        asking = false;
        rebuildWidgets();
    }

    /** Back to the page about earning points. */
    private static final class Question extends Wood {
        Question(int x, int y, Runnable action) {
            super(x, y, 11, 12, say("earn"), action);
            tip(getMessage());
        }

        @Override
        protected boolean lifts() {
            return false;
        }

        @Override
        protected void draw(GuiGraphics g, int mouseX, int mouseY) {
            g.fill(0, 0, 11, 12, 0xFF936946);
            g.fill(1, 1, 10, 11, lit() ? 0xFFFFFBEF : 0xFFFFF0D8);
            Art.text(g, "?", 3, 2, Book.RED, 0);
        }
    }

    // ---- moving the tree and picking skills

    private float[] place() {
        return PLACES.getOrDefault(last, new float[] {0, 0});
    }

    boolean onMap(double x, double y) {
        return x >= MAP_X && y >= MAP_Y && x < MAP_X + MAP_W && y < MAP_Y + MAP_H;
    }

    @Nullable
    private Node at(double x, double y) {
        if (tree == null || !onMap(x, y)) return null;
        double mx = x - MAP_X - Math.round(place()[0]), my = y - MAP_Y - Math.round(place()[1]);
        for (Node node : nodes.values()) if (Math.abs(mx - node.x) <= node.size / 2f && Math.abs(my - node.y) <= node.size / 2f) return node;
        return null;
    }

    private void move(double x, double y) {
        float[] at = place();
        // the middle of the page always stays on the tree
        at[0] = (float) Math.max(MAP_W / 2f - maxX, Math.min(MAP_W / 2f - minX, at[0] + x));
        at[1] = (float) Math.max(MAP_H / 2f - maxY, Math.min(MAP_H / 2f - minY, at[1] + y));
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (super.mouseClicked(x, y, button)) return true;
        if (button != 0 || !onMap(fit.toX(x), fit.toY(y))) return false;
        held = true;
        moved = false;
        return true;
    }

    @Override
    public void padSpots(Out out) {
        if (tree == null) return;
        float x = MAP_X + Math.round(place()[0]), y = MAP_Y + Math.round(place()[1]);
        for (Node node : nodes.values()) {
            float nx = x + node.x - node.size / 2f, ny = y + node.y - node.size / 2f;
            out.add(nx, ny, node.size, node.size);
        }
    }

    /** X learns the skill that is picked: it asks first, like the button. */
    @Nullable
    @Override
    public Object padExtra() {
        Node open = nodes.get(picked);
        if (open == null || state(open) != Skill.State.AFFORDABLE) return null;
        asking = true;
        rebuildWidgets();
        return children().stream().filter(child -> child instanceof TextButton button && button.getMessage().equals(say("yes"))).findFirst().orElse(null);
    }

    /** Moves the tree until the whole skill is on the page. */
    @Override
    public float[] padShow(float x, float y, float w, float h) {
        if (x >= MAP_X + MAP_W || y < MAP_Y - 200) return new float[2];
        float[] before = place().clone();
        int edge = 12;
        float right = Math.max(0, x + w + edge - MAP_X - MAP_W), left = Math.max(0, MAP_X + edge - x), down = Math.max(0, y + h + edge - MAP_Y - MAP_H), up = Math.max(0, MAP_Y + edge - y);
        move(left - right, up - down);
        return new float[]{place()[0] - before[0], place()[1] - before[1]};
    }

    private double pulled;

    @Override
    public boolean mouseDragged(double x, double y, int button, double moveX, double moveY) {
        if (!held) return super.mouseDragged(x, y, button, moveX, moveY);
        pulled += Math.abs(moveX) + Math.abs(moveY);
        if (pulled > 4) moved = true;
        if (moved) move(moveX / fit.scale(), moveY / fit.scale());
        return true;
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        boolean clicked = held && !moved;
        held = false;
        pulled = 0;
        if (clicked) {
            Node node = at(fit.toX(x), fit.toY(y));
            String id = node == null ? "" : node.skill.id();
            if (!id.equals(picked)) {
                minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.BOOK_PAGE_TURN, 1));
                pick(id);
            }
        }
        return super.mouseReleased(x, y, button);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double amount) {
        if (!onMap(fit.toX(x), fit.toY(y))) return false;
        move(hasShiftDown() ? amount * 24 : 0, hasShiftDown() ? 0 : amount * 24);
        return true;
    }

    // ---- drawing

    @Override
    protected void behind(GuiGraphics g) {
        g.fill(0, 0, width, height, 0xA8140A05);
    }

    @Override
    protected void below(GuiGraphics g, int mouseX, int mouseY) {
        Book.open(g, 28, 31, 604, 316, 444);
        g.flush();
        if (tree == null) {
            Book.words(g, font.split(say("none"), 300), LEFT, TOP + 30, Book.SOFT);
            return;
        }
        map(g, mouseX, mouseY);
        Book.title(g, tree.getConfig().title().getString(), LEFT, TOP - 3, 90);
        Art.picture(g, Art.of("bar_empty"), LEFT + 108, TOP + 2, 132, 9);
        g.blit(Art.of("bar_full"), LEFT + 108, TOP + 2, 0, 0, Math.round(132 * share()), 9, 132, 9);
        int points = tree.getPointsLeft();
        Art.text(g, (points == 0 ? say("points.none") : points == 1 ? say("points.one") : say("points", points)).getString(), LEFT + 250, TOP + 2, points > 0 ? Book.RED : Book.SOFT, 0);
        Node open = nodes.get(picked);
        if (open == null) earning(g);
        else skill(g, open);
    }

    private float share() {
        return tree.hasExperience() && tree.getRequiredExperience() > 0 ? Math.max(0, Math.min(1, tree.getExperienceProgress())) : 0;
    }

    private void map(GuiGraphics g, int mouseX, int mouseY) {
        fit.clip(g, MAP_X, MAP_Y, MAP_X + MAP_W, MAP_Y + MAP_H);
        float[] at = place();
        String path = last.getPath();
        boolean drawn = WAYS.containsKey(path);
        // the drawing is larger than the window and slides a little when the tree is pulled
        if (drawn) Art.picture(g, Art.of("paths/" + path), MAP_X - 38 + slide(at[0] - MAP_W / 2f, .12f, 38), MAP_Y - 25 + slide(at[1] - MAP_H / 2f, .1f, 25), 460, 300);
        g.pose().pushPose();
        g.pose().translate(MAP_X + Math.round(at[0]), MAP_Y + Math.round(at[1]), 0);
        g.drawManaged(() -> {
            for (Object each : tree.getConfig().normalConnections()) way(g, (ClientSkillConnectionConfig) each);
        });
        Node over = at(mouseX, mouseY);
        for (Node node : nodes.values()) {
            float x = node.x + at[0], y = node.y + at[1];
            if (x < -20 || y < -20 || x > MAP_W + 20 || y > MAP_H + 20) continue;
            node(g, node, node == over && !held);
        }
        g.pose().popPose();
        g.disableScissor();
        if (!drawn) return;
        g.flush();
        g.pose().pushPose();
        g.pose().translate(0, 0, 300); // above the skills' items
        Art.picture(g, Art.of("paths/" + path + "_frame"), MAP_X - 12, MAP_Y - 12, 408, 274);
        g.pose().popPose();
    }

    private static int slide(float pulled, float share, int most) {
        return Math.round(Math.max(-most, Math.min(most, pulled * share)));
    }

    private void way(GuiGraphics g, ClientSkillConnectionConfig way) {
        Node a = nodes.get(way.skillAId()), b = nodes.get(way.skillBId());
        if (a == null || b == null) return;
        boolean hasA = state(a) == Skill.State.UNLOCKED, hasB = state(b) == Skill.State.UNLOCKED, both = hasA && hasB;
        float dx = b.x - a.x, dy = b.y - a.y;
        int length = Math.round((float) Math.sqrt(dx * dx + dy * dy)), color = both ? 0xFF7D0D19 : hasA || hasB ? 0xFFA97A58 : 0xFFD3AA8A;
        g.pose().pushPose();
        g.pose().translate(a.x, a.y, 0);
        g.pose().mulPose(Axis.ZP.rotation((float) Math.atan2(dy, dx)));
        if (!both) g.fill(0, -1, length, 1, color);
        else for (int x = 0; x < length; x += 6) g.fill(x, -1, Math.min(length, x + 4), 2, color);
        g.pose().popPose();
    }

    private void node(GuiGraphics g, Node node, boolean over) {
        int x = node.x - node.size / 2, y = node.y - node.size / 2;
        String look = look(node);
        if (node.skill.id().equals(picked)) {
            Book.frame(g, x - 3, y - 3, node.size + 6, node.size + 6, Book.RED);
            Book.frame(g, x - 2, y - 2, node.size + 4, node.size + 4, 0xFFE0AC48);
        } else if (over) Book.frame(g, x - 2, y - 2, node.size + 4, node.size + 4, 0xFF936946);
        frame(g, node, look, x, y);
    }

    private static void frame(GuiGraphics g, Node node, String look, int x, int y) {
        Book.node(g, node.kind, look, x, y);
        int in = (node.size - 16) / 2;
        icon(g, node.what.icon(), x + in, y + in);
        g.flush();
        g.pose().pushPose();
        g.pose().translate(0, 0, 200);
        if (look.equals("no")) g.fill(x + in, y + in, x + in + 16, y + in + 16, 0x99DDB594);
        if (look.equals("done")) Book.seal(g, x + node.size - 7, y + node.size - 7);
        g.pose().popPose();
    }

    private static void icon(GuiGraphics g, ClientIconConfig icon, int x, int y) {
        if (icon instanceof ClientIconConfig.ItemIconConfig item) g.renderFakeItem(item.item(), x, y);
        else if (icon instanceof ClientIconConfig.TextureIconConfig texture) Art.picture(g, texture.texture(), x, y, 16, 16);
        else if (icon instanceof ClientIconConfig.EffectIconConfig effect) g.blit(x - 1, y - 1, 0, 18, 18, net.minecraft.client.Minecraft.getInstance().getMobEffectTextures().get(effect.effect()));
    }

    private void skill(GuiGraphics g, Node node) {
        Words words = words(node.what);
        Skill.State state = state(node);
        Book.title(g, words.name, RIGHT, TOP - 3, WIDE);
        Art.text(g, Art.shorten(words.ukrainian, WIDE), RIGHT, TOP + 15, Book.SOFT, 0);
        Book.divider(g, RIGHT, TOP + 26, WIDE);
        frame(g, node, look(node), RIGHT + (32 - node.size) / 2 - 3, TOP + 41 + (32 - node.size) / 2);
        int cost = node.what.cost();
        Component status = switch (state) {
            case UNLOCKED -> say("known");
            case AVAILABLE, AFFORDABLE -> say(cost == 1 ? "cost.one" : "cost", cost);
            case EXCLUDED -> say("excluded");
            default -> say("locked");
        };
        int color = state == Skill.State.UNLOCKED ? Book.GREEN : look(node).equals("now") ? Book.RED : Book.SOFT;
        if (words.school != null) Art.text(g, Art.shorten(words.school.getString(), WIDE - 38), RIGHT + 38, TOP + 46, Book.INK, 0);
        Book.line(g, status, RIGHT + 38, TOP + (words.school == null ? 53 : 58), color);
        int y = Book.words(g, font.split(words.text, WIDE), RIGHT, TOP + 86, Book.INK) + 12;
        if (look(node).equals("no")) {
            Collection<?> before = (Collection<?>) tree.getConfig().skillNormalNeighborsReversed().get(node.skill.id());
            String names = before == null ? "" : before.stream().map(id -> nodes.get((String) id)).filter(java.util.Objects::nonNull).map(each -> each.what.title().getString())
                    .collect(java.util.stream.Collectors.joining(say("or").getString()));
            if (!names.isEmpty()) {
                Book.line(g, say("first"), RIGHT, y, Book.RED);
                Book.words(g, font.split(Component.literal(names), WIDE), RIGHT, y + 12, Book.INK);
            }
        } else if (state == Skill.State.AVAILABLE) {
            int more = Math.max(1, cost - tree.getPointsLeft());
            Book.line(g, say(more == 1 ? "more.one" : "more", more), RIGHT, TOP + 246, Book.SOFT);
        } else if (state == Skill.State.AFFORDABLE && asking) {
            Book.words(g, font.split(say(cost == 1 ? "sure.one" : "sure", cost), WIDE), RIGHT, TOP + 190, Book.RED);
        }
    }

    private void earning(GuiGraphics g) {
        String path = last.getPath();
        Book.title(g, tree.getConfig().title().getString(), RIGHT, TOP - 3, WIDE);
        Book.divider(g, RIGHT, TOP + 18, WIDE);
        int ways = WAYS.getOrDefault(path, 0);
        if (ways == 0) return;
        Book.line(g, say("earn"), RIGHT, TOP + 52, Book.RED);
        int y = TOP + 66;
        for (int k = 0; k < ways; k++) {
            Art.picture(g, Art.of("bead"), RIGHT + 1, y + 1, 7, 6);
            y = Book.words(g, font.split(say("earn." + path + "." + k), WIDE - 14), RIGHT + 14, y, Book.INK);
            String more = "skills.earn." + path + "." + k + ".more";
            if (net.minecraft.client.resources.language.I18n.exists("vatracolonies.menus." + more)) y = Book.words(g, font.split(PauseMenu.text(more), WIDE - 14), RIGHT + 14, y, Book.SOFT);
            y += 6;
        }
        Book.words(g, font.split(say("books"), WIDE), RIGHT, Math.max(y + 4, TOP + 204), Book.INK);
        Book.words(g, font.split(say("note." + path), WIDE), RIGHT, Math.max(y + 26, TOP + 228), Book.SOFT);
    }

    @Override
    @Nullable
    protected Component tipAt(int mouseX, int mouseY) {
        if (tree == null) return null;
        if (mouseX >= LEFT + 108 && mouseX < LEFT + 240 && mouseY >= TOP && mouseY < TOP + 13) return tree.hasExperience() ? say("level", tree.getCurrentLevel(), Math.round(share() * 100)) : null;
        Node node = held ? null : at(mouseX, mouseY);
        return node == null || node.skill.id().equals(picked) ? null : node.what.title();
    }

    // ---- the rest

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        var skills = OtherMods.key("key.puffish_skills.open");
        if (minecraft.options.keyInventory.matches(key, scan) || skills != null && skills.matches(key, scan)) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    /** The server has to answer, and it stands still while a single-player world is paused. */
    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
