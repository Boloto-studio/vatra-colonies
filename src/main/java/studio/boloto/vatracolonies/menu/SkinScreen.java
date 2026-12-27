package studio.boloto.vatracolonies.menu;

import com.mojang.logging.LogUtils;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;
import org.slf4j.Logger;
import studio.boloto.vatracolonies.menu.SkinShelf.Skin;

/**
 * Picks a skin, with the camp in full view and the character trying it on. Nothing leaves the computer until "Yes" on the second step.
 * FancyMenu's button opens this by its class name, so it must keep its name and a constructor without parameters.
 */
public final class SkinScreen extends Screen {
    private enum Step { CHOOSE, SURE, SENDING }

    private record Line(FormattedCharSequence text, int y, int color) {}

    private static final Logger LOG = LogUtils.getLogger();
    /** From the pack's menu parts. Without the pack, plain colours are used. */
    private static final ResourceLocation PAPER = kit("panel_paper"), SLOT = kit("slot"), RED = kit("button_red"), RED_HOVER = kit("button_red_hover");
    private static final int INK = 0xFF351406, SOFT_INK = 0xFF7A4F33, BAD = 0xFF93171D, GOOD = 0xFF2C5A34;
    private static final int EDGE = 6, PAD = 12, CELL = 20, ROW = 23;
    /** Only one file window at a time, even when this screen is closed and opened again. */
    private static boolean choosing;

    @Nullable
    private final Screen before = Minecraft.getInstance().screen;
    private final List<Line> lines = new ArrayList<>();
    private List<Skin> saved = List.of();
    private Step step = Step.CHOOSE;
    @Nullable
    private Skin picked;
    @Nullable
    private Component message;
    private int messageColor, scroll, scrollEnd, panel;
    private boolean kit, loaded;

    public SkinScreen() {
        super(Component.translatable("vatracolonies.skin.title"));
    }

    private static ResourceLocation kit(String name) {
        return new ResourceLocation("vatra", "textures/gui/kit/" + name + ".png");
    }

    private static Component say(String key, Object... with) {
        return Component.translatable("vatracolonies.skin." + key, with);
    }

    // ---- layout

    @Override
    protected void init() {
        if (!loaded) saved = SkinShelf.saved();
        loaded = true;
        kit = minecraft.getResourceManager().getResource(PAPER).isPresent();
        lines.clear();
        panel = Math.min(220, width / 2 - EDGE);
        switch (step) {
            case CHOOSE -> choose();
            case SURE -> sure();
            case SENDING -> write(say("sending"), write(title, top(), INK) + 6, INK);
        }
    }

    private int left() {
        return EDGE + PAD;
    }

    private int inner() {
        return panel - 2 * PAD;
    }

    private static int top() {
        return EDGE + PAD;
    }

    /** @return where the next thing goes */
    private int write(Component text, int y, int color) {
        for (FormattedCharSequence line : font.split(text, inner())) {
            lines.add(new Line(line, y, color));
            y += 9;
        }
        return y;
    }

    private void choose() {
        int y = write(title.copy().withStyle(ChatFormatting.BOLD), top(), INK) + 3;
        y = write(say("hint"), y, SOFT_INK) + 3;
        Button file = addRenderableWidget(Button.builder(say(choosing ? "choosing" : "choose"), b -> chooseFile()).bounds(left(), y, inner(), 20).build());
        file.active = !choosing;
        y += ROW;
        CycleButton<Boolean> arms = addRenderableWidget(CycleButton.booleanBuilder(say("arms.slim"), say("arms.classic")).withInitialValue(picked != null && picked.slim())
                .create(left(), y, inner(), 20, say("arms"), (b, slim) -> {
                    if (picked == null) return;
                    picked = picked.withArms(slim);
                    CamperSkin.tryOn(picked.texture(), slim);
                }));
        arms.active = picked != null;
        y += ROW;

        // from the bottom up: back, change, and what it means or what just happened
        int bottom = height - EDGE - PAD - 20;
        addRenderableWidget(Button.builder(CommonComponents.GUI_BACK, b -> onClose()).bounds(left(), bottom, inner(), 20).build());
        bottom -= ROW;
        Button change = addRenderableWidget(new RedButton(left(), bottom, inner(), say("change"), b -> askFirst()));
        change.active = picked != null;
        Component note = message != null ? message : say("everywhere");
        bottom -= 9 * font.split(note, inner()).size() + 3;
        write(note, bottom, message != null ? messageColor : INK);

        int columns = Math.max(1, inner() / CELL), rows = (bottom - 3 - y - 11) / CELL;
        if (rows < 1) return; // a tiny window and a long message
        scrollEnd = Math.max(0, (saved.size() + columns - 1) / columns - rows);
        scroll = Math.min(scroll, scrollEnd);
        write(say(saved.isEmpty() ? "saved_none" : scrollEnd > 0 ? "saved_more" : "saved"), y, SOFT_INK);
        y += 11;
        for (int i = 0; i < rows * columns && i + scroll * columns < saved.size(); i++) {
            int n = i + scroll * columns;
            addRenderableWidget(new Face(left() + i % columns * CELL, y + i / columns * CELL, saved.get(n), n + 1));
        }
    }

    private void sure() {
        int y = write(say("sure").copy().withStyle(ChatFormatting.BOLD), top(), BAD) + 6;
        y = write(say("sure.text", minecraft.getUser().getName()), y, INK) + 8;
        addRenderableWidget(new RedButton(left(), y, inner(), say("sure.yes"), b -> change()));
        addRenderableWidget(Button.builder(say("sure.no"), b -> show(Step.CHOOSE, null, 0)).bounds(left(), y + ROW, inner(), 20).build());
    }

    private void show(Step step, @Nullable Component message, int color) {
        this.step = step;
        this.message = message;
        messageColor = color;
        if (message != null) minecraft.getNarrator().sayNow(message);
        rebuildWidgets();
    }

    // ---- choosing

    private void wear(Skin skin) {
        picked = skin;
        CamperSkin.tryOn(skin.texture(), skin.slim());
        MenuScene.lookAtSelf();
        show(Step.CHOOSE, null, 0);
    }

    private void open(Path file) {
        if (step != Step.CHOOSE) return;
        try {
            Skin skin = SkinShelf.read(file);
            SkinShelf.save(skin);
            saved = SkinShelf.saved();
            scroll = 0;
            wear(skin);
        } catch (SkinShelf.Refused e) {
            show(Step.CHOOSE, e.why, BAD);
        }
    }

    @Override
    public void onFilesDrop(List<Path> files) {
        if (!files.isEmpty()) open(files.get(0));
    }

    /** The system's own file window. It holds up whoever opens it until it is closed, so it gets a thread of its own. */
    private void chooseFile() {
        if (choosing) return;
        choosing = true;
        // some systems open it with a shell command, so nothing but plain words may get into it
        String title = plain(say("dialog")), type = plain(say("dialog_type"));
        Minecraft mc = minecraft;
        Thread thread = new Thread(() -> {
            String file = null;
            boolean failed = false;
            try (MemoryStack stack = MemoryStack.stackPush()) {
                PointerBuffer endings = stack.mallocPointer(2);
                endings.put(stack.UTF8("*.png")).put(stack.UTF8("*.PNG")).flip();
                file = TinyFileDialogs.tinyfd_openFileDialog(title, null, endings, type, false);
            } catch (RuntimeException | LinkageError e) {
                LOG.warn("Couldn't open the file window", e);
                failed = true;
            }
            String chosen = file;
            boolean broken = failed;
            mc.execute(() -> {
                choosing = false;
                if (mc.screen instanceof SkinScreen screen) screen.chosen(chosen, broken);
            });
        }, "Vatra skin file window");
        thread.setDaemon(true);
        thread.start();
        rebuildWidgets();
    }

    private void chosen(@Nullable String file, boolean failed) {
        if (step != Step.CHOOSE) return;
        if (failed) {
            show(Step.CHOOSE, say("no_dialog"), BAD);
        } else if (file == null) {
            rebuildWidgets();
        } else {
            try {
                Path path = Path.of(file);
                if (Files.exists(path)) open(path);
                else rebuildWidgets();
            } catch (InvalidPathException e) {
                show(Step.CHOOSE, say("unreadable"), BAD);
            }
        }
    }

    private static String plain(Component text) {
        return text.getString().replaceAll("[^\\p{L}\\p{N} ]", "");
    }

    // ---- changing it for real

    private void askFirst() {
        if (picked == null) return;
        if (!testing() && !SkinUpload.isToken(minecraft.getUser().getAccessToken())) show(Step.CHOOSE, say("offline"), BAD);
        else show(Step.SURE, null, 0);
    }

    private static boolean testing() {
        return MenuConfig.on(MenuConfig.skinUploadTest);
    }

    private void change() {
        Skin skin = picked;
        if (skin == null || step != Step.SURE) return;
        show(Step.SENDING, null, 0);
        if (testing()) {
            minecraft.tell(() -> answered(skin, SkinUpload.Answer.DONE, true));
            return;
        }
        Minecraft mc = minecraft;
        SkinUpload.send(mc.getUser().getAccessToken(), skin.png(), skin.slim(), answer -> mc.execute(() -> answered(skin, answer, false)));
    }

    /** Also runs when the screen was closed in the meantime. */
    private void answered(Skin skin, SkinUpload.Answer answer, boolean test) {
        LOG.info("Changing the skin: {}{}", answer, test ? " (test, nothing was sent)" : "");
        boolean done = answer == SkinUpload.Answer.DONE;
        if (done) {
            CamperSkin.change(skin.texture(), skin.slim());
            SkinShelf.save(skin);
        }
        if (Minecraft.getInstance().screen != this) return;
        if (done) {
            saved = SkinShelf.saved();
            scroll = 0;
            MenuScene.lookAtSelf();
        }
        show(Step.CHOOSE, say(test ? "done_test" : answer.name().toLowerCase(Locale.ROOT)), done ? GOOD : BAD);
    }

    // ---- the rest of the screen

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        if (!MenuScene.drawPlain(g)) renderBackground(g);
        if (kit) slices(g, PAPER, EDGE, EDGE, panel, height - 2 * EDGE, 12, 12, 64, 64);
        else g.fill(EDGE, EDGE, EDGE + panel, height - EDGE, 0xFFFFDCC1);
        for (Line line : lines) g.drawString(font, line.text, left(), line.y, line.color, false);
        super.render(g, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double amount) {
        int to = Math.max(0, Math.min(scrollEnd, scroll - (int) Math.signum(amount)));
        if (step != Step.CHOOSE || to == scroll) return super.mouseScrolled(x, y, amount);
        scroll = to;
        rebuildWidgets();
        return true;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return step != Step.SENDING;
    }

    @Override
    public void onClose() {
        minecraft.setScreen(before);
    }

    @Override
    public void removed() {
        CamperSkin.takeOff();
    }

    /** Draws a picture at any size: corners stay as they are, edges and middle repeat. */
    private static void slices(GuiGraphics g, ResourceLocation texture, int x, int y, int w, int h, int borderX, int borderY, int textureW, int textureH) {
        for (int[] row : cuts(h, borderY, textureH)) {
            for (int[] column : cuts(w, borderX, textureW)) {
                g.blit(texture, x + column[0], y + row[0], column[1], row[1], column[2], row[2], textureW, textureH);
            }
        }
    }

    /** Pieces along one side: where it goes, where it is in the picture, how long. */
    private static List<int[]> cuts(int size, int border, int texture) {
        List<int[]> cuts = new ArrayList<>();
        cuts.add(new int[]{0, 0, border});
        int middle = texture - 2 * border;
        for (int at = border; at < size - border; at += middle) cuts.add(new int[]{at, border, Math.min(middle, size - border - at)});
        cuts.add(new int[]{size - border, texture - border, border});
        return cuts;
    }

    /** The main action, in wax red. */
    private final class RedButton extends Button {
        RedButton(int x, int y, int width, Component text, OnPress press) {
            super(x, y, width, 20, text, press, DEFAULT_NARRATION);
        }

        @Override
        public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            if (!kit || !active) {
                super.renderWidget(g, mouseX, mouseY, partialTick);
                return;
            }
            slices(g, isHoveredOrFocused() ? RED_HOVER : RED, getX(), getY(), width, height, 20, 4, 200, 20);
            renderString(g, font, isHoveredOrFocused() ? 0xFFFFFFA0 : 0xFFFFFFFF);
        }
    }

    /** One of the player's skins: its face in a slot. */
    private final class Face extends AbstractButton {
        private final Skin skin;

        Face(int x, int y, Skin skin, int number) {
            super(x, y, 18, 18, say("face", number));
            this.skin = skin;
        }

        @Override
        public void onPress() {
            wear(skin);
        }

        @Override
        public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            boolean chosen = picked != null && picked.id().equals(skin.id());
            if (chosen || isHoveredOrFocused()) g.fill(getX() - 1, getY() - 1, getX() + 19, getY() + 19, chosen ? 0xFFB22520 : 0xFFC19759);
            if (kit) g.blit(SLOT, getX(), getY(), 0, 0, 18, 18, 18, 18);
            else g.fill(getX(), getY(), getX() + 18, getY() + 18, 0xFF351406);
            PlayerFaceRenderer.draw(g, skin.texture(), getX() + 1, getY() + 1, 16);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput out) {
            defaultButtonNarrationText(out);
        }
    }
}
