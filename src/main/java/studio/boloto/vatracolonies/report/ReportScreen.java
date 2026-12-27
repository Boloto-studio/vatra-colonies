package studio.boloto.vatracolonies.report;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Checkbox;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraftforge.fml.loading.FMLPaths;
import org.jetbrains.annotations.Nullable;

/** "Report a bug". FancyMenu's button opens this by its class name, so it must keep its name and a constructor without parameters. */
public final class ReportScreen extends SendingScreen {
    private static final String[] SEVERITY = {"small", "annoying", "blocked"};

    private String text = "", before = "", contact = "";
    private int severity = 1;
    private boolean picture = true, log = true, looked;
    @Nullable
    private byte[] shot;
    @Nullable
    private Button send;

    public ReportScreen() {
        super("title");
    }

    @Override
    protected int panelWidth() {
        return 300;
    }

    @Override
    int form() {
        int y = write(title.copy().withStyle(ChatFormatting.BOLD), top(), TEXT) + 3;
        // everything but the two text boxes has a fixed height, so they share what is left
        int note = linesOf(say("cleaned")), spare = lowest() - y - (11 + 4 + 11 + 5 + 11 + ROW + 2 + 22 + note + 5 + ROW + 20);
        // in a very small window the two lines that only help go first
        boolean tight = spare - 13 < 44;
        if (tight) spare += 13;
        else {
            y = write(say("hint"), y, SOFT) + 5;
            spare -= linesOf(say("hint")) + 5;
        }
        int big = Math.max(20, Math.min(56, spare * 3 / 5)), small = Math.max(20, Math.min(36, spare - big));

        y = write(say("what"), y, TEXT) + 2;
        TextBox what = addRenderableWidget(new TextBox(font, left(), y, inner(), big, Component.empty(), say("what")));
        what.setValue(text);
        what.setValueListener(value -> {
            text = value;
            if (send != null) send.active = !text.isBlank();
        });
        if (text.isEmpty()) setInitialFocus(what);
        y = write(say("before"), y + big + 4, TEXT) + 2;
        TextBox doing = addRenderableWidget(new TextBox(font, left(), y, inner(), small, say("optional"), say("before")));
        doing.setValue(before);
        doing.setValueListener(value -> before = value);

        y += small + 5;
        if (!tight) y = write(say("severity"), y, TEXT) + 2;
        int third = (inner() - 6) / 3;
        for (int i = 0; i < 3; i++) {
            int n = i, x = left() + i * (third + 3);
            Component name = say("severity." + SEVERITY[i]);
            Button.OnPress press = b -> {
                severity = n;
                rebuildWidgets();
            };
            addRenderableWidget(i == severity ? new RedButton(x, y, third, name, press) : Button.builder(name, press).bounds(x, y, third, 20).build());
        }
        y += ROW + 2;

        int half = inner() / 2;
        Checkbox withPicture = addRenderableWidget(new Checkbox(left(), y, half, 20, say("picture"), picture && shot != null) {
            @Override
            public void onPress() {
                super.onPress();
                picture = selected();
            }
        });
        withPicture.active = shot != null;
        addRenderableWidget(new Checkbox(left() + half, y, half, 20, say("log"), log) {
            @Override
            public void onPress() {
                super.onPress();
                log = selected();
            }
        });
        y = write(say("cleaned"), y + 22, SOFT) + 5;

        EditBox name = addRenderableWidget(new EditBox(font, left() + 5, y + 6, inner() - 10, 12, say("contact")) {
            @Override
            public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
                int x = getX() - 5, top = getY() - 6;
                g.fill(x, top, x + width + 10, top + 20, isFocused() ? TextBox.EDGE_LIT : TextBox.EDGE);
                g.fill(x + 1, top + 1, x + width + 9, top + 19, TextBox.INSIDE);
                super.renderWidget(g, mouseX, mouseY, partialTick);
            }
        });
        name.setBordered(false);
        name.setMaxLength(60);
        name.setHint(say("contact"));
        name.setValue(contact);
        name.setResponder(value -> contact = value);
        y += ROW;

        send = addRenderableWidget(new RedButton(left(), y, inner() - 73, say("send"), b -> send()));
        send.active = !text.isBlank();
        addRenderableWidget(Button.builder(CommonComponents.GUI_BACK, b -> onClose()).bounds(left() + inner() - 70, y, 70, 20).build());
        return y + 20;
    }

    private void send() {
        Report report = new Report("bug");
        report.say(text, before, SEVERITY[severity], contact);
        byte[] seen = picture ? shot : null;
        boolean withLog = log;
        send(report, r -> {
            if (seen != null) r.addPicture(seen);
            if (withLog) r.addLog("log.txt", FMLPaths.GAMEDIR.get().resolve("logs/latest.log"));
            r.addMods();
        });
    }

    /** The first time, before anything of this screen is drawn, the window shows just the game. */
    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        if (!looked) {
            looked = true;
            if (minecraft.level != null) {
                g.flush();
                try (NativeImage image = Screenshot.takeScreenshot(minecraft.getMainRenderTarget())) {
                    shot = image.asByteArray();
                } catch (IOException e) {
                    LogUtils.getLogger().warn("No picture for the bug report", e);
                }
                rebuildWidgets();
            }
        }
        super.render(g, mouseX, mouseY, partialTick);
    }
}
