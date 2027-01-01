package studio.boloto.vatracolonies.deck;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Whether the game runs on a Steam Deck. Asked before anything of Minecraft is loaded, so nothing of it may be named here. Everywhere else
 * none of this package is switched on: no events, no mixins, no settings file.
 */
public final class DeckHere {
    /** For tests: a pipe that stands in for the Deck's controls, see tools/deck/pad.py. */
    static final String TEST = System.getProperty("vatra.deck.test");
    public static final boolean YES = look();

    private DeckHere() {}

    private static boolean look() {
        if (TEST != null) return true;
        if (!System.getProperty("os.name", "").equals("Linux")) return false;
        try {
            String board = Files.readString(Path.of("/sys/devices/virtual/dmi/id/product_name")).trim();
            return board.equals("Jupiter") || board.equals("Galileo"); // the LCD and the OLED one
        } catch (IOException | RuntimeException e) {
            return false;
        }
    }
}
