package studio.boloto.vatracolonies.report;

import net.minecraftforge.common.ForgeConfigSpec;
import studio.boloto.vatracolonies.hints.HintConfig;

/** The [bugReports] part of config/vatracolonies-client.toml. */
public final class ReportConfig {
    private static ForgeConfigSpec.ConfigValue<String> address;

    private ReportConfig() {}

    public static void define(ForgeConfigSpec.Builder builder) {
        builder.push("bugReports");
        address = builder.comment("Where the \"Report a bug\" screen sends reports. Empty: reports are only saved in the vatra-reports folder.").define("address", "https://reports.boloto.studio/report");
        builder.pop();
    }

    /** Whether reports are sent at all, or only saved on this computer. */
    public static boolean sends() {
        return !address().isEmpty();
    }

    public static void send(boolean on) {
        address.set(on ? address.getDefault() : "");
        address.save();
    }

    static String address() {
        return HintConfig.SPEC.isLoaded() ? address.get().trim() : "";
    }
}
