package studio.boloto.vatracolonies.menu;

/** Checks and repairs skin pictures. Pixels are rows from the top, with the alpha in the highest byte; the order of the colours doesn't matter. */
final class SkinPicture {
    static final int SIZE = 64, OLD_HEIGHT = 32;
    /** Nothing bigger is even read. A real skin has a few KB; some drawing programs add a lot of notes, which are lost when it's written again. */
    static final int FILE_LIMIT = 1 << 20;
    /** What Minecraft's service takes. */
    static final int UPLOAD_LIMIT = 24 * 1024;

    private static final long SIGNATURE = 0x89504E470D0A1A0AL;

    private SkinPicture() {}

    /** Width and height from the start of a PNG file, or null if it isn't one. Read before unpacking, so a tiny file can't ask for a huge picture. */
    static int[] size(byte[] file) {
        if (file.length < 33) return null;
        java.nio.ByteBuffer b = java.nio.ByteBuffer.wrap(file);
        if (b.getLong() != SIGNATURE || b.getInt() != 13 || b.getInt() != 0x49484452) return null; // "IHDR"
        return new int[]{b.getInt(), b.getInt()};
    }

    static boolean goodSize(int[] size) {
        return size[0] == SIZE && (size[1] == SIZE || size[1] == OLD_HEIGHT);
    }

    /** Turns an old 64x32 picture into a 64x64 one the way the game does: the left arm and leg are the right ones mirrored. */
    static int[] full(int[] pixels) {
        int[] p = java.util.Arrays.copyOf(pixels, SIZE * SIZE);
        if (pixels.length == p.length) return p;
        mirror(p, 4, 16, 20, 48, 4, 4); // leg
        mirror(p, 8, 16, 24, 48, 4, 4);
        mirror(p, 0, 20, 24, 52, 4, 12);
        mirror(p, 4, 20, 20, 52, 4, 12);
        mirror(p, 8, 20, 16, 52, 4, 12);
        mirror(p, 12, 20, 28, 52, 4, 12);
        mirror(p, 44, 16, 36, 48, 4, 4); // arm
        mirror(p, 48, 16, 40, 48, 4, 4);
        mirror(p, 40, 20, 40, 52, 4, 12);
        mirror(p, 44, 20, 36, 52, 4, 12);
        mirror(p, 48, 20, 32, 52, 4, 12);
        mirror(p, 52, 20, 44, 52, 4, 12);
        // old skins often have a solid colour where the hat goes, which would be a box around the head
        if (all(p, 32, 0, 32, 32, false)) {
            for (int y = 0; y < 16; y++) for (int x = 32; x < 64; x++) p[y * SIZE + x] &= 0xFFFFFF;
        }
        return p;
    }

    /** The picture as the game shows it: the body itself can't be see-through, only what is worn over it. */
    static int[] shown(int[] pixels) {
        int[] p = pixels.clone();
        solid(p, 0, 0, 32, 16);
        solid(p, 0, 16, 64, 16);
        solid(p, 16, 48, 32, 16);
        return p;
    }

    /** Slim arms are 3 pixels wide, so the last 2 columns of both arms stay empty. */
    static boolean looksSlim(int[] pixels) {
        return all(pixels, 54, 20, 2, 12, true) && all(pixels, 46, 52, 2, 12, true);
    }

    private static boolean all(int[] p, int x, int y, int w, int h, boolean clear) {
        for (int i = y; i < y + h; i++) for (int j = x; j < x + w; j++) {
            int alpha = p[i * SIZE + j] >>> 24;
            if (clear ? alpha != 0 : alpha < 128) return false;
        }
        return true;
    }

    private static void solid(int[] p, int x, int y, int w, int h) {
        for (int i = y; i < y + h; i++) for (int j = x; j < x + w; j++) p[i * SIZE + j] |= 0xFF000000;
    }

    private static void mirror(int[] p, int x, int y, int toX, int toY, int w, int h) {
        for (int i = 0; i < h; i++) for (int j = 0; j < w; j++) p[(toY + i) * SIZE + toX + w - 1 - j] = p[(y + i) * SIZE + x + j];
    }
}
