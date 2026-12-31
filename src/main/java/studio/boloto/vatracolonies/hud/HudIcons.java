package studio.boloto.vatracolonies.hud;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Small pictures drawn pixel by pixel. Every letter is a colour, a dot is empty. */
final class HudIcons {
    private static final Map<Character, Integer> COLOURS = Map.ofEntries(
            Map.entry('B', 0x7FB4E6), Map.entry('C', 0x9FE0EE), Map.entry('H', 0xF0907C), Map.entry('K', 0x1b100b),
            Map.entry('M', 0xB98A5C), Map.entry('N', 0xC4DE86), Map.entry('O', 0xD98E48), Map.entry('P', 0xF4C488),
            Map.entry('R', 0xC8453A), Map.entry('S', 0xC9CED0), Map.entry('W', 0xF4F1E6), Map.entry('b', 0x3F6FB4),
            Map.entry('c', 0x4C9DB8), Map.entry('e', 0x28406E), Map.entry('m', 0x7E5736), Map.entry('n', 0x6C9440),
            Map.entry('o', 0x9A5626), Map.entry('q', 0x4E3422), Map.entry('r', 0x7E1C1E), Map.entry('s', 0x8C9498),
            Map.entry('t', 0x555D62), Map.entry('w', 0xD8C8A8));

    /** For icon(...) in Paint: the colours as they are, without a coat. */
    static final int PLAIN = -1;
    private static final int COAT = 0x1000000, EDGE = 0x2000000, DEEP = 0x3000000; // M, m and q of a mount take its coat's colour

    static final Icon HEART = icon(".RR...Rr.", "RHHR.RRRr", "RHRRRRRRr", "RRRRRRRrr", ".RRRRRrr.", "..RRRrr..", "...Rrr...", "....r....");
    static final Icon BOLT = icon("...NNN.", "..NNn..", ".NNn...", "NNNNNn.", "..NNn..", ".NNn...", ".Nn....", ".n.....");
    static final Icon GEM = icon("...B...", "..BWb..", ".BWBbb.", "BWBBbbe", ".BBbbe.", "..bbe..", "...e...");
    static final Icon MEAT = icon("...OOO.", "..OPPOo", "..OPOOo", "..OOOoo", "..Oooo.", ".Ww....", "Ww.....");
    static final Icon SHIELD = icon("SSSSsssst", "SWSSsssst", "SWSSsssst", "SWSSsssst", "SSSSssstt", ".SSSsstt.", "..SSstt..", "...Stt...", "....t....");
    static final Icon BUBBLE = icon("..CCC..", ".CWWCc.", "CWCCCcc", "CWCCCcc", "CCCCccc", ".Ccccc.", "..ccc..");
    static final Icon HORSE = icon(
            "......mm..mm....", ".....mMmmMMm....", ".....mMMMMMMm...", "....mMMMMMMMm...",
            "...mMMMKMMMMm...", "...mMMMMMMMMMm..", "..mqMMMMMMMMMMm.", "..mqMMMMMMMMMMMm",
            ".mqqMMMmmMMMMMMm", ".mqMMMMm.mMMMmm.", ".mqMMMMm..mmm...", "mqqMMMMm........",
            "mqMMMMMMm.......", "mqMMMMMMm.......", "mqMMMMMMMm......", "mmmmmmmmmmm.....");
    static final Icon PAW = icon(
            "................", "................", ".....MM..MM.....", "....MMMqMMMq....",
            "....MMMqMMMq....", "....MMqqMMqq....", "..MM..q..q.MM...", ".MMMq....qMMMq..",
            ".MMqq.MMM.MMqq..", "..qq.MMMMM.qq...", "....MMMMMMq.....", "...MMMMMMMMq....",
            "...MMMMMMMqq....", "...MMMqqMMqq....", "....qqq..qqq....", "................");

    private HudIcons() {}

    /** Runs of one colour: x, y, length, colour. */
    static final class Icon {
        final int[] runs;

        private Icon(int[] runs) {
            this.runs = runs;
        }
    }

    static int shade(int rgb, float by) {
        int r = Math.min(255, Math.round((rgb >> 16 & 255) * by)), g = Math.min(255, Math.round((rgb >> 8 & 255) * by)), b = Math.min(255, Math.round((rgb & 255) * by));
        return r << 16 | g << 8 | b;
    }

    /** The colour of a run, on a mount with this coat. */
    static int colour(int run, int coat) {
        return switch (run & 0xF000000) {
            case COAT -> coat == PLAIN ? run & 0xFFFFFF : coat;
            case EDGE -> coat == PLAIN ? run & 0xFFFFFF : shade(coat, .66F);
            case DEEP -> coat == PLAIN ? run & 0xFFFFFF : shade(coat, .42F);
            default -> run;
        };
    }

    static Icon icon(String... rows) {
        List<Integer> runs = new ArrayList<>();
        for (int y = 0; y < rows.length; y++) {
            for (int x = 0; x < rows[y].length(); ) {
                char c = rows[y].charAt(x);
                int end = x;
                while (end < rows[y].length() && rows[y].charAt(end) == c) end++;
                if (COLOURS.containsKey(c)) runs.addAll(List.of(x, y, end - x, COLOURS.get(c) | (c == 'M' ? COAT : c == 'm' ? EDGE : c == 'q' ? DEEP : 0)));
                x = end;
            }
        }
        return new Icon(runs.stream().mapToInt(Integer::intValue).toArray());
    }
}
