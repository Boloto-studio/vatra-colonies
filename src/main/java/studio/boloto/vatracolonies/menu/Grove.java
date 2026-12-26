package studio.boloto.vatracolonies.menu;

import java.util.Random;

/** Dark spruces around the camp, so the scene doesn't end at the edge of the building plan. The same ones every time. */
final class Grove {
    interface Place {
        void block(int x, int y, int z, boolean log);
    }

    private Grove() {}

    /** @param eye where the viewer is, @param look what it looks at; nothing is planted behind the viewer or in between */
    static void plant(int count, float from, float to, float cx, float cz, float[] eye, float[] look, long seed, Place place) {
        Random random = new Random(seed);
        float vx = look[0] - eye[0], vz = look[2] - eye[2], length = (float) Math.sqrt(vx * vx + vz * vz);
        vx /= length;
        vz /= length;
        int[][] trees = new int[count][];
        int planted = 0;
        for (int attempt = 0; attempt < count * 40 && planted < count; attempt++) {
            double a = random.nextDouble() * Math.PI * 2, d = from + (to - from) * random.nextDouble();
            int x = (int) Math.round(cx + Math.sin(a) * d), z = (int) Math.round(cz + Math.cos(a) * d);
            float along = (x - eye[0]) * vx + (z - eye[2]) * vz, aside = Math.abs((x - eye[0]) * vz - (z - eye[2]) * vx);
            if (along < 2 || aside > along * 1.1f + 1 || along < length + 2 && aside < 4.5f + along * 0.35f) continue;
            boolean free = true;
            for (int i = 0; i < planted; i++) free &= Math.abs(trees[i][0] - x) + Math.abs(trees[i][1] - z) > 3;
            if (!free) continue;
            trees[planted++] = new int[]{x, z};
            tree(x, z, 6 + random.nextInt(6), random, place);
        }
    }

    private static void tree(int x, int z, int height, Random random, Place place) {
        int bare = 1 + random.nextInt(2);
        for (int y = 1; y < height; y++) place.block(x, y, z, true);
        place.block(x, height, z, false);
        place.block(x, height + 1, z, false);
        int widest = height > 9 ? 3 : 2;
        for (int y = height; y > bare; y--) {
            int down = height - y;
            int r = Math.min(widest, (down % 2 == 0 ? 0 : 1) + down / 3);
            if (r == 0) r = down == 0 ? 0 : 1;
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (dx == 0 && dz == 0 || r > 0 && Math.abs(dx) == r && Math.abs(dz) == r && r > 1) continue;
                    place.block(x + dx, y, z + dz, false);
                }
            }
        }
    }
}
