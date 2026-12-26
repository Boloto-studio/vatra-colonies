package studio.boloto.vatracolonies.menu;

import java.util.ArrayList;
import java.util.List;
import org.joml.Vector3f;

/**
 * The light of the menu scene: faint blue moonlight, which never changes, and the campfire, which flickers. They are kept apart so the
 * blocks can be lit once and only the strength of the fire's share changes each frame. Knows nothing about the game's own lighting,
 * which needs a world.
 */
final class CampLight {
    interface Solid {
        boolean at(int x, int y, int z);
    }

    /** A small steady light, such as a lantern. */
    record Lamp(float x, float y, float z, float strength) {}

    private static final Vector3f MOON = new Vector3f(-0.45f, 0.75f, 0.5f).normalize();
    /** How much brighter than a vertex colour can say the fire may be; the drawing multiplies it back in. */
    static final float FIRE_RANGE = 3f;
    private static final float[][] SPREAD = {{0, 0.15f, 0}, {0.22f, 0.4f, 0.1f}, {-0.2f, 0.3f, 0.18f}, {0.05f, 0.65f, -0.22f}};

    private final Solid solid;
    private final Vector3f fire;
    private final List<Lamp> lamps = new ArrayList<>();

    CampLight(Solid solid, Vector3f fire) {
        this.solid = solid;
        this.fire = fire;
    }

    void lamp(Lamp lamp) {
        lamps.add(lamp);
    }

    /** Moonlight and lamps on a point that faces n. */
    Vector3f still(float x, float y, float z, Vector3f n, boolean shadows, Vector3f out) {
        float away = Math.max(0, distance(x, y, z, fire.x, fire.y, fire.z) - 7f);
        float haze = 1f / (1f + away * away * 0.012f);
        float open = shadows ? openness(x, y, z, n) : 1f;
        float sky = (0.6f + 0.4f * n.y) * open * haze;
        float moon = Math.max(0, n.dot(MOON)) * haze;
        if (moon > 0 && shadows && blocked(x, y, z, x + MOON.x * 9, y + MOON.y * 9, z + MOON.z * 9)) moon = 0;
        out.set(0.12f * sky + 0.17f * moon, 0.16f * sky + 0.23f * moon, 0.27f * sky + 0.35f * moon);
        for (Lamp lamp : lamps) {
            float s = lamp.strength * lit(x, y, z, n, lamp.x, lamp.y, lamp.z, 1.3f);
            if (s < 0.004f || shadows && blocked(x, y, z, lamp.x, lamp.y, lamp.z)) continue;
            out.add(s, s * 0.62f, s * 0.28f);
        }
        return out;
    }

    /** The campfire's light at full strength, before the flicker. */
    Vector3f fire(float x, float y, float z, Vector3f n, boolean shadows, Vector3f out) {
        float s = 2.7f * lit(x, y, z, n, fire.x, fire.y + 0.45f, fire.z, 2.5f);
        if (s < 0.004f) return out.set(0);
        if (shadows) {
            int seen = 0;
            for (float[] d : SPREAD) if (!blocked(x, y, z, fire.x + d[0], fire.y + d[1], fire.z + d[2])) seen++;
            s *= (0.12f + 0.88f * seen / SPREAD.length) * (0.45f + 0.55f * openness(x, y, z, n));
        }
        return out.set(s, s * 0.53f, s * 0.2f);
    }

    private static float lit(float x, float y, float z, Vector3f n, float lx, float ly, float lz, float reach) {
        float dx = lx - x, dy = ly - y, dz = lz - z;
        float d = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (d < 1e-3f) return 1;
        float facing = (n.x * dx + n.y * dy + n.z * dz) / d;
        float fade = Math.max(0, 1 - d / 16f);
        // a little light reaches faces turned away, as real ground and leaves throw some back
        return (0.16f + 0.84f * Math.max(0, facing)) / (1 + d * d / (reach * reach)) * fade;
    }

    /** 1 out in the open, less in corners between blocks. */
    private float openness(float x, float y, float z, Vector3f n) {
        int hit = 0;
        for (int i = 0; i < 4; i++) {
            float a = (i & 1) == 0 ? 0.35f : -0.35f, b = (i & 2) == 0 ? 0.35f : -0.35f;
            float px = x + n.x * 0.3f, py = y + n.y * 0.3f, pz = z + n.z * 0.3f;
            if (Math.abs(n.y) > 0.7f) {
                px += a;
                pz += b;
            } else if (Math.abs(n.x) > 0.7f) {
                py += a;
                pz += b;
            } else {
                px += a;
                py += b;
            }
            if (solidAt(px, py, pz)) hit++;
        }
        return 1 - 0.17f * hit;
    }

    private boolean blocked(float x, float y, float z, float tx, float ty, float tz) {
        float dx = tx - x, dy = ty - y, dz = tz - z;
        float d = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        int steps = (int) (d / 0.2f);
        for (int i = 1; i < steps; i++) {
            float t = (float) i / steps;
            if (solidAt(x + dx * t, y + dy * t, z + dz * t)) return true;
        }
        return false;
    }

    private boolean solidAt(float x, float y, float z) {
        return solid.at((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z));
    }

    private static float distance(float x, float y, float z, float a, float b, float c) {
        return (float) Math.sqrt((x - a) * (x - a) + (y - b) * (y - b) + (z - c) * (z - c));
    }

    /** The fire's strength at a moment, around 1. */
    static float flicker(float t) {
        return 0.94f + 0.07f * (float) Math.sin(t * 9.1) + 0.06f * (float) Math.sin(t * 14.7 + 1.3) + 0.05f * (float) Math.sin(t * 23.9 + 4) * (float) Math.sin(t * 1.7);
    }
}
