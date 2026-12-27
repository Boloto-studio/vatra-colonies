package studio.boloto.vatracolonies.menu;

import com.mojang.logging.LogUtils;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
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
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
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
public final class SkinScreen extends PanelScreen {
    private enum Step { CHOOSE, SURE, SENDING }

    private static final Logger LOG = LogUtils.getLogger();
    /** A face is 16 pixels, drawn twice as big. */
    private static final int CELL = 38;
    /** Only one file window at a time, even when this screen is closed and opened again. */
    private static boolean choosing;

    private List<Skin> saved = List.of();
    private Step step = Step.CHOOSE;
    @Nullable
    private Skin picked;
    @Nullable
    private Component message;
    private int messageColor, scroll, scrollEnd;
    private boolean loaded;

    public SkinScreen() {
        super(Component.translatable("vatracolonies.skin.title"));
    }

    private static Component say(String key, Object... with) {
        return Component.translatable("vatracolonies.skin." + key, with);
    }

    // ---- layout

    @Override
    protected int build() {
        if (!loaded) saved = SkinShelf.saved();
        loaded = true;
        return switch (step) {
            case CHOOSE -> choose();
            case SURE -> sure();
            case SENDING -> write(say("sending"), write(title, top(), TEXT) + 6, TEXT);
        };
    }

    private int choose() {
        int y = write(title.copy().withStyle(ChatFormatting.BOLD), top(), TEXT) + 3;
        y = write(say("hint"), y, SOFT) + 3;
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
        y += ROW + 3;

        // what has to fit below the skins: what it means or what just happened, change, back
        Component note = message != null ? message : say("everywhere");
        int below = 5 + linesOf(note) + 4 + ROW + 20;
        int columns = Math.max(1, (inner() + 2) / CELL), all = (saved.size() + columns - 1) / columns;
        int rows = Math.min(all, Math.max(0, (lowest() - below - y - 11) / CELL));
        scrollEnd = Math.max(0, all - rows);
        scroll = Math.min(scroll, scrollEnd);
        if (rows > 0 || saved.isEmpty()) y = write(say(saved.isEmpty() ? "saved_none" : scrollEnd > 0 ? "saved_more" : "saved"), y, SOFT) + 3;
        for (int i = 0; i < rows * columns && i + scroll * columns < saved.size(); i++) {
            int n = i + scroll * columns;
            addRenderableWidget(new Face(left() + i % columns * CELL, y + i / columns * CELL, saved.get(n), n + 1));
        }
        y = write(note, y + rows * CELL + 5, message != null ? messageColor : TEXT) + 4;
        Button change = addRenderableWidget(new RedButton(left(), y, inner(), say("change"), b -> askFirst()));
        change.active = picked != null;
        addRenderableWidget(Button.builder(CommonComponents.GUI_BACK, b -> onClose()).bounds(left(), y + ROW, inner(), 20).build());
        return y + ROW + 20;
    }

    private int sure() {
        int y = write(say("sure").copy().withStyle(ChatFormatting.BOLD), top(), BAD) + 6;
        y = write(say("sure.text", minecraft.getUser().getName()), y, TEXT) + 8;
        addRenderableWidget(new RedButton(left(), y, inner(), say("sure.yes"), b -> change()));
        addRenderableWidget(Button.builder(say("sure.no"), b -> show(Step.CHOOSE, null, 0)).bounds(left(), y + ROW, inner(), 20).build());
        return y + ROW + 20;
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
    public void removed() {
        CamperSkin.takeOff();
    }

    /** One of the player's skins: its face in a slot. */
    private final class Face extends AbstractButton {
        private final Skin skin;

        Face(int x, int y, Skin skin, int number) {
            super(x, y, 36, 36, say("face", number));
            this.skin = skin;
        }

        @Override
        public void onPress() {
            wear(skin);
        }

        @Override
        public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            boolean chosen = picked != null && picked.id().equals(skin.id());
            if (chosen || isHoveredOrFocused()) g.fill(getX() - 1, getY() - 1, getX() + 37, getY() + 37, chosen ? 0xFFB22520 : 0xFFC19759);
            if (kit) g.blit(SLOT, getX(), getY(), 36, 36, 0, 0, 18, 18, 18, 18);
            else g.fill(getX(), getY(), getX() + 36, getY() + 36, 0xFF351406);
            PlayerFaceRenderer.draw(g, skin.texture(), getX() + 2, getY() + 2, 32);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput out) {
            defaultButtonNarrationText(out);
        }
    }
}
