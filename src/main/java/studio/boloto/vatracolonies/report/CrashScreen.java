package studio.boloto.vatracolonies.report;

import java.nio.file.Path;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Checkbox;

/** After a crash, at the next start. */
final class CrashScreen extends SendingScreen {
    private final Path crash;
    private String text = "";
    private boolean never;

    CrashScreen(Path crash) {
        super("crash.title");
        this.crash = crash;
    }

    @Override
    int form() {
        int y = write(title.copy().withStyle(ChatFormatting.BOLD), top(), TEXT) + 4;
        y = write(say("crash.text"), y, SOFT) + 6;
        y = write(say("crash.what"), y, TEXT) + 2;
        TextBox box = addRenderableWidget(new TextBox(font, left(), y, inner(), 48, say("optional"), say("crash.what")));
        box.setValue(text);
        box.setValueListener(value -> text = value);
        if (text.isEmpty()) setInitialFocus(box);
        y += 48 + 4;
        addRenderableWidget(new Checkbox(left(), y, inner(), 20, say("crash.never"), never) {
            @Override
            public void onPress() {
                super.onPress();
                never = selected();
            }
        });
        y += ROW + 2;
        addRenderableWidget(new RedButton(left(), y, inner(), say("crash.send"), b -> {
            Report report = new Report("crash");
            report.say(text, "", "", "");
            if (never) CrashWatch.neverAsk();
            send(report, r -> {
                r.addCrash(crash);
                r.addMods();
            });
        }));
        addRenderableWidget(Button.builder(say("crash.not_now"), b -> onClose()).bounds(left(), y + ROW, inner(), 20).build());
        return y + ROW + 20;
    }

    @Override
    public void onClose() {
        if (never) CrashWatch.neverAsk();
        super.onClose();
    }
}
