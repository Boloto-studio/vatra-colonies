package studio.boloto.vatracolonies.deck;

/** The Deck's buttons, in the order of their pictures (tools/deck/glyphs.py). The last ones are only pictures. */
public enum PadButton {
    A(7), B(5), X(6), Y(4), L1(3), R1(2), L2(-1), R2(-1), L3(22), R3(26), L4(41), L5(15), R4(42), R5(16),
    UP(8), DOWN(11), LEFT(10), RIGHT(9), VIEW(12), MENU(14), LPAD(17), RPAD(18), LSTICK(-1), RSTICK(-1), DPAD(-1);

    public static final PadButton[] REAL = java.util.Arrays.copyOf(values(), RPAD.ordinal() + 1);
    /** Steam's own button, the one with three dots, and the touch sensors: which bit they are in a report. */
    static final int STEAM = 13, DOTS = 50, LPAD_TOUCH = 19, RPAD_TOUCH = 20, LSTICK_TOUCH = 46, RSTICK_TOUCH = 47;

    /** Which bit it is in the Deck's report; the triggers are read by how far they are pulled. */
    final int bit;

    PadButton(int bit) {
        this.bit = bit;
    }

    long mask() {
        return 1L << ordinal();
    }

    /** Its picture as a letter of the game's font. */
    String glyph() {
        return String.valueOf((char) (0xF6D0 + ordinal()));
    }
}
