package studio.boloto.vatracolonies.menus;

import com.mojang.blaze3d.platform.GlUtil;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import org.slf4j.Logger;

/**
 * Picks one of the quick choices for the graphics when the game is started for the first time, from what the computer has. It only does that once: the
 * file {@code vatra_graphics.txt} in the game folder remembers it. Beautiful is never picked, that is for the player to do.
 */
final class FirstGraphics {
    private static final Logger LOG = LogUtils.getLogger();
    private static final String SIZED = "The interface size is automatic since version 0.1.0.\n";
    private static boolean looked;

    private FirstGraphics() {}

    /** When the main menu opens. */
    static void pick() {
        if (looked) return;
        looked = true;
        Minecraft minecraft = Minecraft.getInstance();
        Path file = minecraft.gameDirectory.toPath().resolve("vatra_graphics.txt");
        if (Files.exists(file)) {
            sizeOnce(minecraft, file);
            return;
        }
        String card = GlUtil.getRenderer(), choice = fitting(card, Runtime.getRuntime().availableProcessors());
        try {
            Files.writeString(file, "Vatra picked its graphics settings on the first start: " + choice + ", for " + card + "\nDelete this file to let it pick again.\n" + SIZED);
        } catch (IOException e) {
            LOG.error("Could not write {}", file, e); // then it would pick at every start and undo what the player changes
            return;
        }
        LOG.info("First start: {} graphics for {}", choice, card);
        SettingsPages.take(choice, minecraft.options);
    }

    /** The pack used to start everyone with size 3, which is small on anything finer than full HD. Who still has it gets the automatic one, once. */
    private static void sizeOnce(Minecraft minecraft, Path file) {
        try {
            if (Files.readString(file).contains(SIZED.trim())) return;
            Files.writeString(file, SIZED, StandardOpenOption.APPEND);
        } catch (IOException e) {
            LOG.error("Could not update {}", file, e);
            return;
        }
        if (minecraft.options.guiScale().get() != 3) return;
        minecraft.options.guiScale().set(0);
        minecraft.options.save();
        minecraft.tell(minecraft::resizeDisplay); // not while a screen is being set up
    }

    /** @param threads how many things the processor can do at once */
    static String fitting(String card, int threads) {
        String name = " " + card.toLowerCase(Locale.ROOT).replaceAll("\\((r|tm)\\)", "").replaceAll("[^a-z0-9]+", " ") + " ";
        if (has(name, "llvmpipe", "softpipe", "swiftshader", "microsoft basic", "gdi generic")) return "potato";
        if (has(name, " intel ") && !has(name, " arc ")) return "potato";
        if (deck(card)) return "deck";
        // Macs: their screens are very fine, so the plain chips start lighter than a Pro, Max or Ultra
        if (has(name, " apple ") && !has(name, " pro ", " max ", " ultra ")) return "light";
        // the stronger graphics built into newer AMD processors
        if (has(name, " 680m", " 780m", " 880m", " 890m")) return "light";
        if (has(name, " amd ", " radeon ", " ati ") && !has(name, " rx ", " pro ", " vii ", " vega 56 ", " vega 64 ", " r9 ")) return "potato";
        if (name.matches(".* (gt|mx|geforce) ?\\d{3}m?x? .*")) return "potato";
        if (name.matches(".* gtx (\\d{3}|1050|1050 ti|1630|1650) .*") || has(name, " rx 4", " rx 5 ", " rx 550", " rx 560", " r9 ", " mx") || threads <= 4) return "light";
        return "balanced";
    }

    /** Whether this is a Steam Deck. It gets faster shaders than Light's. */
    static boolean deck(String card) {
        return has(card.toLowerCase(Locale.ROOT), "vangogh", "van gogh", "gpu 0405", "gpu 0932");
    }

    private static boolean has(String name, String... words) {
        for (String word : words) if (name.contains(word)) return true;
        return false;
    }
}
