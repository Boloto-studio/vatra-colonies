package studio.boloto.vatracolonies.menus;

import com.mojang.blaze3d.systems.RenderSystem;
import io.ejekta.bountiful.bounty.BountyData;
import io.ejekta.bountiful.bounty.BountyDataEntry;
import io.ejekta.bountiful.bounty.BountyInfo;
import io.ejekta.bountiful.bounty.BountyRarity;
import io.ejekta.bountiful.content.BountyItem;
import io.ejekta.bountiful.content.gui.BoardScreenHandler;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.lwjgl.opengl.GL11;
import studio.boloto.vatracolonies.Network;
import studio.boloto.vatracolonies.board.BoardServer;

/** A village's notice board: a wooden board under a little roof with the jobs pinned to it, and the player's own jobs hanging below. Bountiful does the rest. */
public final class NoticeBoard extends MenuScreen implements MenuAccess<BoardScreenHandler> {
    private static final int X = 106, Y = 50, W = 428, H = 238, COLUMNS = 4, SHOWN = 12, NOTE_W = 86, NOTE_H = 60, CARRIED = 4;
    private static final int BIG_X = 220, BIG_Y = 74, BIG_W = 200, BIG_H = 188;
    private static final ResourceLocation ROOF = Art.of("board_roof"), POST = Art.of("board_post");

    private record Job(int slot, ItemStack stack, BountyData data, BountyRarity rarity) {}

    private final BoardScreenHandler menu;
    private final Map<String, LivingEntity> models = new HashMap<>();
    private final Map<Integer, Integer> places = new HashMap<>();
    private List<Job> jobs = List.of(), mine = List.of();
    private int open = -1;
    private long opened;

    private NoticeBoard(BoardScreenHandler menu, Component title) {
        super(ScreenSwap.Kind.BOARD, title, null);
        this.menu = menu;
    }

    /** Takes the place of Bountiful's own window. */
    static NoticeBoard of(Screen usual) {
        return new NoticeBoard(((MenuAccess<?>) usual).getMenu() instanceof BoardScreenHandler menu ? menu : null, usual.getTitle());
    }

    private static Component say(String key, Object... with) {
        return PauseMenu.text("board." + key, with);
    }

    @Override
    public BoardScreenHandler getMenu() {
        return menu;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        if (open >= 0) {
            open(-1);
            return;
        }
        minecraft.player.closeContainer();
    }

    /** Where on the board a note hangs. It stays there while the window is open, whatever else is taken. */
    private int place(int slot) {
        places.keySet().removeIf(s -> jobs.stream().noneMatch(j -> j.slot == s));
        return places.computeIfAbsent(slot, s -> {
            int free = 0;
            while (places.containsValue(free)) free++;
            return free;
        });
    }

    private static Job read(int slot, ItemStack stack) {
        return new Job(slot, stack.copy(), (BountyData) BountyData.Companion.get(stack), ((BountyInfo) BountyInfo.Companion.get(stack)).getRarity());
    }

    @Override
    public void tick() {
        if (minecraft.player == null || !minecraft.player.isAlive()) return;
        List<Job> now = new ArrayList<>(), carried = new ArrayList<>();
        for (int i = 0; i < 21 && now.size() < SHOWN; i++) {
            ItemStack stack = menu.getSlot(i).getItem();
            if (stack.getItem() instanceof BountyItem) now.add(same(jobs, i, stack));
        }
        Inventory bag = minecraft.player.getInventory();
        for (int i = 0; i < bag.items.size() && carried.size() < CARRIED; i++) {
            ItemStack stack = bag.items.get(i);
            if (stack.getItem() instanceof BountyItem) carried.add(same(mine, i, stack));
        }
        boolean changed = !now.equals(jobs) || !carried.equals(mine);
        jobs = now;
        mine = carried;
        if (open >= 0 && jobs.stream().noneMatch(j -> j.slot == open)) open = -1;
        if (changed) rebuildWidgets();
        else for (var child : children()) if (child instanceof HandInButton button) button.active = done(button.job);
    }

    /** The job as it was read before, if it's still the same one. */
    private static Job same(List<Job> known, int slot, ItemStack stack) {
        for (Job job : known) if (job.slot == slot && ItemStack.isSameItemSameTags(job.stack, stack)) return job;
        return read(slot, stack);
    }

    @Override
    protected void build() {
        if (open >= 0) {
            addRenderableWidget(new TextButton(BIG_X + 24, BIG_Y + BIG_H - 32, 92, say("take"), this::take));
            addRenderableWidget(new TextButton(BIG_X + 120, BIG_Y + BIG_H - 32, 58, say("back"), () -> open(-1)));
            return;
        }
        for (Job job : jobs) addRenderableWidget(new Note(job));
        for (int i = 0; i < mine.size(); i++) {
            HandInButton button = new HandInButton(cardX(i) + 33, 334, mine.get(i));
            button.active = done(mine.get(i));
            addRenderableWidget(button);
        }
    }

    private void open(int slot) {
        open = slot;
        opened = Motion.now();
        rebuildWidgets();
    }

    private void take() {
        int slot = open;
        open(-1);
        minecraft.gameMode.handleInventoryMouseClick(menu.containerId, slot, 0, ClickType.QUICK_MOVE, minecraft.player);
    }

    /** The jobs the player carries, for the journal. */
    static List<Journal.Tale> carried(Player player) {
        List<Journal.Tale> found = new ArrayList<>();
        Inventory bag = player.getInventory();
        String line = say("line").getString();
        for (int i = 0; i < bag.items.size(); i++) {
            if (!(bag.items.get(i).getItem() instanceof BountyItem)) continue;
            Job job = read(i, bag.items.get(i));
            if (job.data.getObjectives().isEmpty()) continue;
            List<Journal.Goal> tasks = new ArrayList<>();
            List<Journal.Gift> gifts = new ArrayList<>();
            List<String> titles = new ArrayList<>();
            for (BountyDataEntry part : job.data.getObjectives()) {
                String todo = say(kills(part) ? "kill" : "bring", part.getAmount(), name(part)).getString();
                titles.add(todo);
                int have = Math.min(have(part), part.getAmount());
                tasks.add(new Journal.Goal(todo + " (" + have + "/" + part.getAmount() + ")", have >= part.getAmount()));
            }
            for (BountyDataEntry part : job.data.getRewards()) gifts.add(new Journal.Gift(icon(part), part.getAmount(), Component.literal(name(part))));
            String kind = say(hard(job) ? "hard" : job.rarity == BountyRarity.COMMON ? "small" : "job").getString();
            // ready to hand in, but not over: the note is still in the bag
            found.add(new Journal.Tale("board:" + i, line, String.join(", ", titles), "",
                List.of(new Journal.Objective(kind, done(job) ? say("ready") : Component.empty(), false, false, tasks, gifts, "")), false));
        }
        return found;
    }

    // ---- what a job says

    private static boolean kills(BountyDataEntry part) {
        return part.getLogicId().getPath().equals("entity");
    }

    private static int have(BountyDataEntry part) {
        if (kills(part)) return part.getCurrent();
        Inventory bag = Minecraft.getInstance().player.getInventory();
        ResourceLocation id = new ResourceLocation(part.getContent());
        boolean tag = part.getLogicId().getPath().equals("item_tag");
        int sum = 0;
        for (ItemStack stack : bag.items)
            if (tag ? stack.is(TagKey.create(Registries.ITEM, id)) : id.equals(ForgeRegistries.ITEMS.getKey(stack.getItem()))) sum += stack.getCount();
        return sum;
    }

    private static boolean done(Job job) {
        return job.data.getObjectives().stream().allMatch(part -> have(part) >= part.getAmount());
    }

    private static String name(BountyDataEntry part) {
        if (part.getName() != null) return Component.translatable(part.getName()).getString();
        ResourceLocation id = new ResourceLocation(part.getContent());
        return kills(part) ? ForgeRegistries.ENTITY_TYPES.getValue(id).getDescription().getString() : new ItemStack(ForgeRegistries.ITEMS.getValue(id)).getHoverName().getString();
    }

    private static ItemStack icon(BountyDataEntry part) {
        ResourceLocation id = part.getIcon() != null ? part.getIcon() : new ResourceLocation(part.getContent());
        var item = ForgeRegistries.ITEMS.getValue(id);
        return new ItemStack(item == null ? Items.PAPER : item);
    }

    // ---- drawing

    @Override
    protected void behind(GuiGraphics g) {
        g.fillGradient(0, 0, width, height, 0xA0120A06, 0xC8120A06);
    }

    @Override
    protected void below(GuiGraphics g, int mouseX, int mouseY) {
        for (int y = Y + 20; y < fit.bottom(); y += 64) for (int x : new int[]{X + 14, X + W - 28}) Art.picture(g, POST, x, y, 14, 64);
        Art.shadow(g, X, Y, W, H);
        Art.panel(g, Art.WOOD, X, Y, W, H);
        g.fill(X + 12, Y + 12, X + W - 12, Y + 24, 0x55120A06);
        Art.picture(g, ROOF, 90, 14, 460, 50);
        TextButton.board(g, 250, 38, 140);
        Art.centered(g, title.getString(), 320, 44, Art.PALE_GOLD, Art.SHADOW);
        if (jobs.isEmpty()) {
            Art.centered(g, say("empty").getString(), 320, 160, Art.CREAM, Art.SHADOW);
            Art.centered(g, say("empty.later").getString(), 320, 172, Art.SAND, Art.SHADOW);
        }
        for (int i = 0; i < mine.size(); i++) card(g, i, mine.get(i));
        if (open < 0) return;
        // the board stays visible behind the note that's being read
        for (Job job : jobs) if (job.slot != open) new Note(job).still(g);
        g.flush();
        // items and creatures are drawn far in front, so forget how far before the note goes on top
        RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
        for (Job job : jobs) if (job.slot == open) big(g, job);
    }

    private int cardX(int i) {
        return 320 - mine.size() * 53 + i * 106;
    }

    /** One of the player's own jobs, hanging from the board on two strings. */
    private void card(GuiGraphics g, int i, Job job) {
        int x = cardX(i), y = 296;
        Art.rope(g, x + 14, Y + H - 4, y + 3);
        Art.rope(g, x + 84, Y + H - 4, y + 3);
        Art.panel(g, Art.PAPER, x, y, 100, 60);
        List<BountyDataEntry> parts = job.data.getObjectives();
        for (int k = 0; k < Math.min(2, parts.size()); k++) {
            BountyDataEntry part = parts.get(k);
            int row = y + (parts.size() == 1 ? 14 : 7) + k * 15, have = Math.min(have(part), part.getAmount());
            g.pose().pushPose();
            g.pose().translate(x + 9, row - 1, 0);
            g.pose().scale(.7F, .7F, 1);
            picture(g, part, 0, 0, 9);
            g.pose().popPose();
            String count = have + "/" + part.getAmount();
            Art.text(g, count, x + 91 - font.width(count), row + 2, have >= part.getAmount() ? Book.GREEN : Art.INK, 0);
            Art.text(g, Art.shorten(name(part), 66 - font.width(count)), x + 23, row + 2, Art.INK, 0);
        }
    }

    /** The creature itself or the thing, 16 by 16 with its left upper corner here. */
    private void picture(GuiGraphics g, BountyDataEntry part, int x, int y, int size) {
        if (!kills(part)) {
            g.renderItem(icon(part), x, y);
            return;
        }
        LivingEntity model = models.computeIfAbsent(part.getContent(), id -> ForgeRegistries.ENTITY_TYPES.getValue(new ResourceLocation(id)).create(minecraft.level) instanceof LivingEntity one ? one : null);
        if (model == null) return;
        int fitted = (int) (size * 1.9F / Math.max(model.getBbHeight(), model.getBbWidth() * 1.7F));
        InventoryScreen.renderEntityInInventory(g, x + 8, y + 16, Math.max(4, fitted), new Quaternionf().rotateZ((float) Math.PI).rotateX(-.2F).rotateY(.5F), null, model);
    }

    private void pay(GuiGraphics g, Job job, int middle, int y) {
        List<BountyDataEntry> pay = job.data.getRewards();
        int wide = -6;
        for (BountyDataEntry part : pay) wide += 18 + (part.getAmount() > 1 ? font.width("" + part.getAmount()) + 1 : 0) + 5;
        int x = middle - wide / 2;
        for (BountyDataEntry part : pay) {
            if (part.getAmount() > 1) {
                Art.text(g, "" + part.getAmount(), x, y + 5, Art.INK, 0);
                x += font.width("" + part.getAmount()) + 1;
            }
            g.renderItem(icon(part), x, y);
            x += 23;
        }
    }

    private static boolean hard(Job job) {
        return job.rarity.ordinal() >= BountyRarity.RARE.ordinal();
    }

    /** The note taken off its nail, large enough to read. Drawn before its two buttons. */
    private void big(GuiGraphics g, Job job) {
        g.fill(fit.left(), fit.top(), fit.right(), fit.bottom(), 0x90120A06);
        Art.shadow(g, BIG_X, BIG_Y, BIG_W, BIG_H);
        Art.panel(g, Art.PAPER, BIG_X, BIG_Y, BIG_W, BIG_H);
        String title = say(hard(job) ? "hard" : job.rarity == BountyRarity.COMMON ? "small" : "job").getString();
        Book.title(g, title, 320 - font.width(title), BIG_Y + 12, BIG_W - 40);
        int y = BIG_Y + 34;
        for (BountyDataEntry part : job.data.getObjectives()) {
            picture(g, part, BIG_X + 20, y, 9);
            var lines = font.split(say(kills(part) ? "kill" : "bring", part.getAmount(), name(part)), BIG_W - 66);
            Book.words(g, lines, BIG_X + 44, y + (lines.size() == 1 ? 5 : 0), Art.INK);
            y += 26;
        }
        Book.divider(g, 240, y + 2, 160);
        y += 12;
        for (BountyDataEntry part : job.data.getRewards()) {
            g.renderItem(icon(part), BIG_X + 20, y);
            var lines = font.split(part.getAmount() > 1 ? say("pay", part.getAmount(), name(part)) : Component.literal(name(part)), BIG_W - 66);
            Book.words(g, lines, BIG_X + 44, y + (lines.size() == 1 ? 5 : 0), Art.INK);
            y += 24;
        }
        if (hard(job)) Book.seal(g, BIG_X + BIG_W - 34, BIG_Y + 8);
    }

    private final class Note extends Wood {
        private final Job job;
        private final int paper;

        Note(Job job) {
            this(job, place(job.slot));
        }

        private Note(Job job, int i) {
            super(X + 24 + i % COLUMNS * 98 + (job.slot * 7) % 5 - 2, Y + 27 + i / COLUMNS * 66 + (job.slot * 11) % 4 - 1, NOTE_W, NOTE_H, say("open"), () -> open(job.slot));
            this.job = job;
            this.paper = (job.slot * 5 + 1) % 4;
        }

        void still(GuiGraphics g) {
            g.pose().pushPose();
            g.pose().translate(getX(), getY(), 0);
            draw(g, -1, -1);
            g.pose().popPose();
        }

        @Override
        protected void draw(GuiGraphics g, int mouseX, int mouseY) {
            if (lit()) g.pose().translate(0, -1, 0);
            Art.picture(g, Art.of("board_note" + paper), 0, 0, 88, 62);
            if (lit()) g.fill(4, 4, NOTE_W - 4, NOTE_H - 4, 0x30FFFFFF);
            List<BountyDataEntry> parts = job.data.getObjectives();
            int n = Math.min(2, parts.size());
            for (int k = 0; k < n; k++) {
                int middle = n == 1 ? NOTE_W / 2 : NOTE_W / 4 + 2 + k * (NOTE_W / 2 - 4);
                String count = "" + parts.get(k).getAmount();
                int left = middle - (18 + font.width(count)) / 2;
                picture(g, parts.get(k), left, 12, 9);
                Art.text(g, count, left + 19, 18, Art.INK, 0);
            }
            g.fill(14, 34, NOTE_W - 14, 35, 0x60603818);
            pay(g, job, NOTE_W / 2, 38);
            if (hard(job)) Book.seal(g, NOTE_W - 16, 3);
        }
    }

    private static final class HandInButton extends TextButton {
        final Job job;

        HandInButton(int x, int y, Job job) {
            super(x - 24, y - 4, 82, say("hand"), () -> Network.sendToServer(new BoardServer.HandIn(job.slot)));
            this.job = job;
        }
    }
}
