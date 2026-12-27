package studio.boloto.vatracolonies.report;

import com.mojang.logging.LogUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;
import studio.boloto.vatracolonies.menu.PanelScreen;

/** What both report screens share: sending, and saying how it went. */
abstract class SendingScreen extends PanelScreen {
    /** Reads files, so it doesn't run on the game's own thread. */
    interface Files {
        void addTo(Report report) throws Exception;
    }

    private boolean sending;
    @Nullable
    private ReportSender.Answer answer;

    SendingScreen(String title) {
        super(say(title));
    }

    static Component say(String key, Object... with) {
        return Component.translatable("vatracolonies.report." + key, with);
    }

    abstract int form();

    @Override
    protected final int build() {
        if (answer != null) return answered(answer);
        if (sending) return write(say("sending"), write(title.copy().withStyle(ChatFormatting.BOLD), top(), TEXT) + 6, SOFT);
        return form();
    }

    private int answered(ReportSender.Answer answer) {
        String key = answer.outcome().name().toLowerCase(java.util.Locale.ROOT);
        boolean good = answer.outcome() == ReportSender.Outcome.SENT || answer.outcome() == ReportSender.Outcome.SAVED;
        int y = write(say(key).copy().withStyle(ChatFormatting.BOLD), top(), good ? GOOD : BAD) + 5;
        y = write(say(key + ".text", answer.number()), y, TEXT) + 8;
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose()).bounds(left(), y, inner(), 20).build());
        return y + 20;
    }

    void send(Report report, Files files) {
        if (sending) return;
        sending = true;
        rebuildWidgets();
        Minecraft mc = Minecraft.getInstance();
        ReportSender.run(() -> {
            ReportSender.Answer result;
            try {
                files.addTo(report);
                result = ReportSender.send(report.text());
            } catch (Exception e) {
                LogUtils.getLogger().warn("Couldn't put the bug report together", e);
                result = new ReportSender.Answer(0, ReportSender.Outcome.FAILED);
            }
            ReportSender.Answer how = result;
            mc.execute(() -> {
                answer = how;
                if (mc.screen == this) rebuildWidgets();
            });
        });
    }
}
