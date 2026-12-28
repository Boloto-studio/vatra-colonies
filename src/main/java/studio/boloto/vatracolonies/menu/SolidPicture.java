package studio.boloto.vatracolonies.menu;

import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;

/**
 * A flat item picture as a solid shape, the way the game shows items in a hand. The pictures come out of the mods they belong to.
 *
 * @param quads four corners each, every corner as x, y, z, u, v; the picture is a square from 0 to 1, half a pixel thick on each side of 0
 */
record SolidPicture(ResourceLocation texture, List<float[]> quads) {
    /** The first of these pictures that exists. */
    static SolidPicture load(ResourceLocation... choices) throws IOException {
        for (ResourceLocation texture : choices) {
            var found = Minecraft.getInstance().getResourceManager().getResource(texture);
            if (found.isEmpty()) continue;
            try (InputStream in = found.get().open(); NativeImage image = NativeImage.read(in)) {
                return new SolidPicture(texture, build(image));
            }
        }
        throw new IOException("None of these pictures exist: " + List.of(choices));
    }

    private static List<float[]> build(NativeImage image) {
        int n = image.getWidth(); // moving pictures have their frames below each other; the first will do
        float t = .5f / 16;
        List<float[]> out = new ArrayList<>();
        for (int y = 0; y < Math.min(n, image.getHeight()); y++) {
            for (int x = 0; x < n; x++) {
                if (!solid(image, x, y, n)) continue;
                float x0 = (float) x / n, x1 = (x + 1f) / n, y1 = 1 - (float) y / n, y0 = 1 - (y + 1f) / n;
                float[] uv = {(x + .2f) / n, (y + .2f) / image.getHeight(), (x + .8f) / n, (y + .8f) / image.getHeight()};
                out.add(quad(uv, x0, y1, t, x0, y0, t, x1, y0, t, x1, y1, t));
                out.add(quad(uv, x1, y1, -t, x1, y0, -t, x0, y0, -t, x0, y1, -t));
                if (!solid(image, x - 1, y, n)) out.add(quad(uv, x0, y1, -t, x0, y0, -t, x0, y0, t, x0, y1, t));
                if (!solid(image, x + 1, y, n)) out.add(quad(uv, x1, y1, t, x1, y0, t, x1, y0, -t, x1, y1, -t));
                if (!solid(image, x, y - 1, n)) out.add(quad(uv, x0, y1, -t, x0, y1, t, x1, y1, t, x1, y1, -t));
                if (!solid(image, x, y + 1, n)) out.add(quad(uv, x0, y0, t, x0, y0, -t, x1, y0, -t, x1, y0, t));
            }
        }
        return out;
    }

    private static boolean solid(NativeImage image, int x, int y, int n) {
        return x >= 0 && y >= 0 && x < n && y < Math.min(n, image.getHeight()) && (image.getPixelRGBA(x, y) >>> 24) > 99;
    }

    private static float[] quad(float[] uv, float... c) {
        return new float[]{c[0], c[1], c[2], uv[0], uv[1], c[3], c[4], c[5], uv[0], uv[3], c[6], c[7], c[8], uv[2], uv[3], c[9], c[10], c[11], uv[2], uv[1]};
    }
}
